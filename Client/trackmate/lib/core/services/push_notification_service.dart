import 'dart:async';

import 'package:dio/dio.dart';
import 'package:firebase_core/firebase_core.dart';
import 'package:firebase_messaging/firebase_messaging.dart';
import 'package:flutter_local_notifications/flutter_local_notifications.dart';
import 'package:go_router/go_router.dart';

import '../router/app_router.dart';
import '../../features/home/home_routes.dart';
import 'active_conversation_tracker.dart';

/// Top-level background message handler — required by
/// `FirebaseMessaging.onBackgroundMessage`, which can run in a separate
/// isolate with no Flutter engine already spun up, hence the
/// `vm:entry-point` pragma and the fresh `Firebase.initializeApp()` call.
///
/// There's nothing else to do here: Android shows the system notification
/// on its own from the FCM `notification` payload while the app is
/// backgrounded/terminated. This handler exists so a data-only payload
/// could be extended later without re-plumbing background delivery.
@pragma('vm:entry-point')
Future<void> firebaseMessagingBackgroundHandler(RemoteMessage message) async {
  await Firebase.initializeApp();
}

/// Owns FCM registration, foreground local-notification display, and
/// tap-to-open navigation.
class PushNotificationService {
  PushNotificationService(this._dio);

  final Dio _dio;

  final FlutterLocalNotificationsPlugin _localNotifications =
      FlutterLocalNotificationsPlugin();

  static const _channelId = 'chat_messages';
  static const _channelName = 'Chat messages';

  bool _initialized = false;
  StreamSubscription<String>? _tokenRefreshSub;
  StreamSubscription<RemoteMessage>? _onMessageSub;
  StreamSubscription<RemoteMessage>? _onMessageOpenedSub;

  /// Sets up the local-notification channel, requests OS notification
  /// permission, and wires up foreground/tap listeners. Safe to call more
  /// than once — later calls are no-ops. Should run once the app has a
  /// mounted router (so tap navigation has somewhere to go), e.g. from
  /// HomeScreen.initState.
  Future<void> initialize() async {
    if (_initialized) return;
    _initialized = true;

    await _localNotifications
        .resolvePlatformSpecificImplementation<
            AndroidFlutterLocalNotificationsPlugin>()
        ?.createNotificationChannel(const AndroidNotificationChannel(
          _channelId,
          _channelName,
          description: 'Notifications for new chat messages',
          importance: Importance.high,
        ));

    await _localNotifications.initialize(
      const InitializationSettings(
        android: AndroidInitializationSettings('@mipmap/ic_launcher'),
      ),
      onDidReceiveNotificationResponse: (response) {
        _openHomeAndClearAll();
      },
    );

    // Handles Android 13+ runtime permission gracefully — if the user
    // denies it, FCM data messages/foreground handling still work, we
    // simply won't be able to show local notifications until they grant
    // it from system settings.
    await FirebaseMessaging.instance.requestPermission(
      alert: true,
      badge: true,
      sound: true,
    );

    _onMessageSub =
        FirebaseMessaging.onMessage.listen(_handleForegroundMessage);
    _onMessageOpenedSub =
        FirebaseMessaging.onMessageOpenedApp.listen(_handleNotificationOpened);

    // Cold-start: the app was launched by tapping a notification.
    final initialMessage =
        await FirebaseMessaging.instance.getInitialMessage();
    if (initialMessage != null) {
      _handleNotificationOpened(initialMessage);
    }
  }

  /// Fetches the current FCM token and registers it with the backend, then
  /// keeps listening for rotation for the rest of the app's lifetime. Call
  /// once the user is authenticated.
  void registerForUser() {
    unawaited(_syncToken());
    _tokenRefreshSub ??= FirebaseMessaging.instance.onTokenRefresh.listen(
      (_) => unawaited(_syncToken()),
    );
  }

  Future<void> _syncToken() async {
    try {
      final token = await FirebaseMessaging.instance.getToken();
      if (token == null || token.isEmpty) return;
      await _dio.post(
        '/api/device-token',
        data: {'token': token},
        options: Options(extra: {'silent': true}),
      );
    } catch (_) {
      // Best-effort — a missed registration just means no push until the
      // next successful sync (app relaunch, token rotation, next login).
    }
  }

  /// Best-effort unregister + local token deletion. Call on logout.
  Future<void> unregisterForUser() async {
    try {
      final token = await FirebaseMessaging.instance.getToken();
      if (token != null && token.isNotEmpty) {
        await _dio.delete(
          '/api/device-token',
          data: {'token': token},
          options: Options(extra: {'silent': true}),
        );
      }
    } catch (_) {
      // ignore — logging out must never get stuck on a network call.
    }
    try {
      await FirebaseMessaging.instance.deleteToken();
    } catch (_) {
      // ignore
    }
    _tokenRefreshSub?.cancel();
    _tokenRefreshSub = null;
  }

  void _handleForegroundMessage(RemoteMessage message) {
    final data = message.data;
    final conversationId = data['conversationId'] as String? ?? '';
    if (conversationId.isEmpty) return;

    // Already viewing this exact conversation — the live SignalR
    // message-append flow already surfaces it, a banner here would just
    // be a redundant echo.
    if (ActiveConversationTracker.current == conversationId) return;

    final title =
        data['title'] as String? ?? message.notification?.title ?? 'New message';
    final body =
        data['body'] as String? ?? message.notification?.body ?? '';

    unawaited(_showLocalNotification(
      conversationId: conversationId,
      title: title,
      body: body,
    ));
  }

  Future<void> _showLocalNotification({
    required String conversationId,
    required String title,
    required String body,
  }) async {
    // Stable per-conversation id/tag — a second message from the same chat
    // updates this same system notification instead of stacking a new one,
    // mirroring the backend's Android collapseKey.
    final notificationId = conversationId.hashCode & 0x7fffffff;
    await _localNotifications.show(
      notificationId,
      title,
      body,
      NotificationDetails(
        android: AndroidNotificationDetails(
          _channelId,
          _channelName,
          tag: conversationId,
          importance: Importance.high,
          priority: Priority.high,
          icon: '@mipmap/ic_launcher',
        ),
      ),
      payload: conversationId,
    );
  }

  void _handleNotificationOpened(RemoteMessage message) {
    final conversationId = message.data['conversationId'] as String?;
    if (conversationId != null && conversationId.isNotEmpty) {
      _openHomeAndClearAll();
    }
  }

  /// Tapping any TrackMate notification clears every pending one from the
  /// system tray — matches common chat-app tray behavior. Lands on Home
  /// rather than the specific conversation, same as a plain app-icon
  /// launch — avoids the missing-title/avatar and broken-back-nav issues
  /// that came from deep-linking straight into `ConversationScreen` with
  /// only a conversation ID and no `Conversation` object.
  void _openHomeAndClearAll() {
    unawaited(_localNotifications.cancelAll());

    final context = rootNavigatorKey.currentContext;
    if (context != null) {
      GoRouter.of(context).go(HomeRoutes.home);
    }
  }

  void dispose() {
    _tokenRefreshSub?.cancel();
    _onMessageSub?.cancel();
    _onMessageOpenedSub?.cancel();
  }
}
