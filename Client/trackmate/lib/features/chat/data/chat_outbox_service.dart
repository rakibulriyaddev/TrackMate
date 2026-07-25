import 'dart:async';
import 'dart:convert';
import 'dart:io';

import 'package:connectivity_plus/connectivity_plus.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:path_provider/path_provider.dart';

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

  Map<String, dynamic> toJson() => {
        'localId': localId,
        'conversationId': conversationId,
        'text': text,
        if (replyToMessageId != null) 'replyToMessageId': replyToMessageId,
      };

  static _PendingSend fromJson(Map<String, dynamic> json) => _PendingSend(
        localId: json['localId'] as String,
        conversationId: json['conversationId'] as String,
        text: json['text'] as String,
        replyToMessageId: json['replyToMessageId'] as String?,
      );
}

/// Queues a chat message when it fails to send because the device has no
/// connectivity, instead of dropping it — [ChatTab] appends an optimistic
/// `isPending` placeholder and hands it here; this then retries automatically
/// once connectivity or the SignalR hub comes back, swapping the placeholder
/// for the real server message on success.
///
/// Persisted to disk (see [_persist]/[_restore]) so a message queued when the
/// app process is killed before it flushes is still sent on next launch,
/// instead of silently disappearing.
class ChatOutboxService {
  ChatOutboxService(this._ref);

  final Ref _ref;
  final List<_PendingSend> _queue = [];
  StreamSubscription<List<ConnectivityResult>>? _connectivitySub;
  StreamSubscription<void>? _reconnectedSub;
  bool _flushing = false;

  Future<File> _queueFile() async {
    final dir = await getApplicationSupportDirectory();
    return File('${dir.path}/chat_outbox.json');
  }

  Future<void> _persist() async {
    try {
      final file = await _queueFile();
      await file
          .writeAsString(jsonEncode(_queue.map((s) => s.toJson()).toList()));
    } catch (_) {
      // Best-effort — a failed write just means this queue entry behaves
      // like before persistence existed (lost if the app is killed).
    }
  }

  Future<void> _restore() async {
    try {
      final file = await _queueFile();
      if (!await file.exists()) return;
      final raw = jsonDecode(await file.readAsString()) as List<dynamic>;
      _queue.addAll(
          raw.map((e) => _PendingSend.fromJson(e as Map<String, dynamic>)));
    } catch (_) {
      // Corrupt or unreadable file — start with an empty queue.
    }
  }

  void start() {
    if (_connectivitySub != null) return;
    // Restore before the first flush attempt so a message queued in a
    // previous app run isn't lost if this launch never sees a connectivity
    // change or reconnect event (e.g. the network was already up).
    _restore().then((_) => flush());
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
    _persist();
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
          await _persist();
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
