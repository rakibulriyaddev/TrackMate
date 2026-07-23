import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../features/auth/presentation/providers/auth_provider.dart';
import '../services/push_notification_service.dart';

/// Riverpod-facing state for the in-app notification bar — a small
/// dismissible list of pending/undismissed pushes, newest first.
class NotificationBarNotifier extends Notifier<List<PendingNotification>> {
  @override
  List<PendingNotification> build() => const [];

  void add(PendingNotification item) {
    state = [
      item,
      ...state.where((p) => p.conversationId != item.conversationId),
    ];
  }

  void dismiss(String conversationId) {
    state = state.where((p) => p.conversationId != conversationId).toList();
  }

  void clearAll() => state = const [];
}

final notificationBarProvider =
    NotifierProvider<NotificationBarNotifier, List<PendingNotification>>(
  NotificationBarNotifier.new,
);

/// Singleton push notification service — lives for the lifetime of the app.
/// Reuses the same authenticated Dio instance as every other API client.
final pushNotificationServiceProvider = Provider<PushNotificationService>((ref) {
  final dio = ref.watch(authApiClientProvider).dio;
  final barNotifier = ref.read(notificationBarProvider.notifier);

  final service = PushNotificationService(
    dio,
    onNewPending: barNotifier.add,
    onCleared: barNotifier.clearAll,
    onDismissed: barNotifier.dismiss,
  );
  ref.onDispose(service.dispose);
  return service;
});

/// Watches auth state and registers/unregisters the device token
/// automatically — mirrors signalRConnectionProvider's lifecycle. Read this
/// provider from HomeScreen to activate it.
final pushRegistrationProvider = FutureProvider<void>((ref) async {
  final user = ref.watch(authStateProvider).valueOrNull;
  final service = ref.read(pushNotificationServiceProvider);
  if (user != null) {
    service.registerForUser();
  }
});
