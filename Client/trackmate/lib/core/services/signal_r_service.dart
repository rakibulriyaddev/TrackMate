import 'dart:async';

import 'package:flutter/foundation.dart';
import 'package:signalr_netcore/signalr_client.dart';

import '../constants/api_constants.dart';
import '../../features/chat/domain/chat_message.dart';

/// Broadcast when a conversation member reads up to [lastReadMessageOrder] —
/// lets the sender's client flip their own messages' ticks to "seen".
class MessagesReadEvent {
  const MessagesReadEvent({
    required this.conversationId,
    required this.userId,
    required this.lastReadMessageOrder,
  });

  final String conversationId;
  final String userId;
  final int lastReadMessageOrder;
}

/// Broadcast to a sender once a recipient's client has acked live receipt of
/// [messageId] — lets the sender's client flip that message's tick to "delivered".
class MessageDeliveredEvent {
  const MessageDeliveredEvent({
    required this.conversationId,
    required this.messageId,
  });

  final String conversationId;
  final String messageId;
}

class SignalRService {
  HubConnection? _connection;
  final _controller = StreamController<ChatMessage>.broadcast();
  final _messagesReadController = StreamController<MessagesReadEvent>.broadcast();
  final _messageDeliveredController =
      StreamController<MessageDeliveredEvent>.broadcast();
  final _reconnectedController = StreamController<void>.broadcast();
  Future<String> Function()? _getToken;
  bool _manuallyDisconnected = false;
  Future<void>? _connecting;
  int _retryCount = 0;
  static const _maxRetries = 3;

  Stream<ChatMessage> get onNewMessage => _controller.stream;
  Stream<MessagesReadEvent> get onMessagesRead => _messagesReadController.stream;
  Stream<MessageDeliveredEvent> get onMessageDelivered =>
      _messageDeliveredController.stream;

  /// Fires when `signalr_netcore`'s own automatic-reconnect (distinct from
  /// [_scheduleReconnect], which only covers the case where auto-reconnect
  /// gave up entirely) re-establishes the hub after a drop — a "we're back
  /// online" signal for anything that wants to retry/resync, e.g. the chat
  /// outbox.
  Stream<void> get onReconnected => _reconnectedController.stream;

  bool get isConnected =>
      _connection?.state == HubConnectionState.Connected;

  /// [getToken] is re-invoked on every (re)connect attempt — including ones
  /// signalr_netcore's own automatic-reconnect makes internally — so a
  /// rotated access token is always picked up, never a stale captured value.
  ///
  /// Callers (the auth-driven provider and [_scheduleReconnect]'s timer) can
  /// land here concurrently — [_connecting] makes a second caller await the
  /// in-flight attempt instead of racing it and orphaning a socket.
  Future<void> connect(Future<String> Function() getToken) {
    if (isConnected) return Future.value();
    final inFlight = _connecting;
    if (inFlight != null) return inFlight;
    // Swallow failure here (and reschedule) rather than letting it propagate —
    // a failed *first* attempt (cold start offline, backend briefly down)
    // never reaches onclose, so this is the only place that can catch it.
    final future = _connectInternal(getToken).catchError((e) {
      debugPrint('SignalR connect failed, will retry: $e');
      _scheduleReconnect();
    });
    _connecting = future;
    return future.whenComplete(() => _connecting = null);
  }

  Future<void> _connectInternal(Future<String> Function() getToken) async {
    _manuallyDisconnected = false;
    _getToken = getToken;

    _connection = HubConnectionBuilder()
        .withUrl(
          '${ApiConstants.baseUrl}/hubs/chat',
          options: HttpConnectionOptions(accessTokenFactory: getToken),
        )
        .withAutomaticReconnect()
        .build();

    _connection!.on('NewMessage', (args) {
      if (args == null || args.isEmpty) return;
      final data = args[0] as Map<String, dynamic>?;
      if (data == null) return;
      final senderId = data['senderId'] as String? ?? '';
      final message = ChatMessage(
        id: data['id'] as String? ?? '',
        conversationId: data['conversationId'] as String? ?? '',
        senderId: senderId,
        senderName: data['senderName'] as String? ?? senderId,
        order: data['order'] as int? ?? 0,
        text: data['text'] as String?,
        sentAt: _parseDate(data['sentAt']),
        isSystem: senderId == 'system',
        replyToMessageId: data['replyToMessageId'] as String?,
        replyToMessageContent: data['replyToMessageContent'] as String?,
      );
      _controller.add(message);
    });

    _connection!.on('MessagesRead', (args) {
      if (args == null || args.isEmpty) return;
      final data = args[0] as Map<String, dynamic>?;
      if (data == null) return;
      _messagesReadController.add(MessagesReadEvent(
        conversationId: data['conversationId'] as String? ?? '',
        userId: data['userId'] as String? ?? '',
        lastReadMessageOrder: data['lastReadMessageOrder'] as int? ?? 0,
      ));
    });

    _connection!.on('MessageDelivered', (args) {
      if (args == null || args.isEmpty) return;
      final data = args[0] as Map<String, dynamic>?;
      if (data == null) return;
      _messageDeliveredController.add(MessageDeliveredEvent(
        conversationId: data['conversationId'] as String? ?? '',
        messageId: data['messageId'] as String? ?? '',
      ));
    });

    // withAutomaticReconnect() only retries for a bounded window (defaults to
    // ~42s total across 4 attempts) then gives up for good and fires onclose.
    // Without this, a single dropped connection (backgrounding, doze, network
    // blip) would end live delivery permanently until the app restarts.
    _connection!.onclose(({error}) {
      debugPrint('SignalR connection closed: $error');
      _scheduleReconnect();
    });

    _connection!.onreconnected(({connectionId}) {
      _reconnectedController.add(null);
    });

    await _connection!.start();
    _retryCount = 0; // reset the budget — this connection stood up fine
  }

  /// Caps consecutive auto-reconnect attempts at [_maxRetries] — after that
  /// it stops retrying on its own until the next explicit connect() call
  /// (auth-state change, app relaunch), rather than retrying forever.
  void _scheduleReconnect() {
    if (_manuallyDisconnected) return;
    if (_retryCount >= _maxRetries) return;
    _retryCount++;
    Future.delayed(const Duration(seconds: 5), () {
      if (_manuallyDisconnected || isConnected) return;
      final getToken = _getToken;
      if (getToken == null) return;
      connect(getToken); // failure reschedules itself, see connect()
    });
  }

  /// Tells the sender their message reached this device. Best-effort —
  /// a dropped ack just means that message's tick stays at "sent" until
  /// the peer's next MarkAsRead (which implies delivered too).
  Future<void> ackDelivered(
    String conversationId,
    String messageId,
    String senderId,
  ) async {
    try {
      await _connection?.invoke(
        'AckDelivered',
        args: [conversationId, messageId, senderId],
      );
    } catch (_) {
      // Non-critical — ignore silently.
    }
  }

  Future<void> disconnect() async {
    _manuallyDisconnected = true;
    _retryCount = 0;
    await _connection?.stop();
    _connection = null;
  }

  DateTime _parseDate(dynamic v) {
    if (v is String) return DateTime.tryParse(v) ?? DateTime.now();
    return DateTime.now();
  }
}
