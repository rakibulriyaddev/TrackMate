import 'dart:async';

import 'package:connectivity_plus/connectivity_plus.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/providers/signal_r_provider.dart';
import 'chat_messages_provider.dart';

class _PendingSend {
  _PendingSend({
    required this.localId,
    required this.conversationId,
    required this.text,
    this.replyToMessageId,
  });

  final String localId;
  final String conversationId;
  final String text;
  final String? replyToMessageId;
}

/// Queues a chat message when it fails to send because the device has no
/// connectivity, instead of dropping it — [ChatTab] appends an optimistic
/// `isPending` placeholder and hands it here; this then retries automatically
/// once connectivity or the SignalR hub comes back, swapping the placeholder
/// for the real server message on success.
///
/// In-memory only — a message still queued when the app process is killed is
/// lost, same as before this existed. Covers "connectivity blips and
/// returns while the app stays running," not a durable offline queue.
class ChatOutboxService {
  ChatOutboxService(this._ref);

  final Ref _ref;
  final List<_PendingSend> _queue = [];
  StreamSubscription<List<ConnectivityResult>>? _connectivitySub;
  StreamSubscription<void>? _reconnectedSub;
  bool _flushing = false;

  void start() {
    if (_connectivitySub != null) return;
    _connectivitySub = Connectivity().onConnectivityChanged.listen((results) {
      if (!results.contains(ConnectivityResult.none)) flush();
    });
    _reconnectedSub =
        _ref.read(signalRServiceProvider).onReconnected.listen((_) => flush());
  }

  void stop() {
    _connectivitySub?.cancel();
    _connectivitySub = null;
    _reconnectedSub?.cancel();
    _reconnectedSub = null;
  }

  void enqueue({
    required String localId,
    required String conversationId,
    required String text,
    String? replyToMessageId,
  }) {
    _queue.add(_PendingSend(
      localId: localId,
      conversationId: conversationId,
      text: text,
      replyToMessageId: replyToMessageId,
    ));
    // Connectivity/reconnect may already be up by the time this is queued
    // (e.g. a one-off timeout rather than a real outage) — try right away
    // instead of waiting for the next transition event.
    flush();
  }

  Future<void> flush() async {
    if (_flushing || _queue.isEmpty) return;
    _flushing = true;
    try {
      final client = _ref.read(chatApiClientProvider);
      // Iterate a snapshot — a send that fails re-enters `_queue` via the
      // catch branch below, which would otherwise loop forever in-place.
      final pending = [..._queue];
      for (final send in pending) {
        try {
          final realMessage = await client.sendMessage(
            conversationId: send.conversationId,
            text: send.text,
            replyToMessageId: send.replyToMessageId,
          );
          _queue.remove(send);
          _ref
              .read(messagesProvider(send.conversationId).notifier)
              .replacePending(send.localId, realMessage);
        } catch (_) {
          // Still offline (or the retry itself timed out) — leave it queued
          // for the next connectivity/reconnect trigger.
        }
      }
    } finally {
      _flushing = false;
    }
  }
}

final chatOutboxServiceProvider = Provider<ChatOutboxService>((ref) {
  final service = ChatOutboxService(ref);
  ref.onDispose(service.stop);
  return service;
});

/// Builds a locally unique placeholder ID for an optimistic outbox message —
/// never sent to the server, only used to find-and-replace it later.
String pendingMessageId() =>
    'pending-${DateTime.now().microsecondsSinceEpoch}';
