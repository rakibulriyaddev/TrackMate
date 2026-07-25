import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'package:trackmate/features/auth/presentation/providers/auth_provider.dart';
import 'package:trackmate/features/chat/data/chat_api_client.dart';
import 'package:trackmate/features/chat/domain/chat_message.dart';

final chatApiClientProvider = Provider<ChatApiClient>((ref) {
  final dio = ref.read(authApiClientProvider).dio;
  return ChatApiClient(dio);
});

class MessagesNotifier
    extends AutoDisposeFamilyAsyncNotifier<List<ChatMessage>, String> {
  bool _hasMore = true;
  int? _nextCursor;
  bool _loadingMore = false;

  /// True until an older-page fetch comes back empty/short, meaning there's
  /// nothing further back in this conversation.
  bool get hasMore => _hasMore;

  @override
  Future<List<ChatMessage>> build(String arg) async {
    final client = ref.read(chatApiClientProvider);
    final page = await client.getMessages(arg);
    _hasMore = page.hasMore;
    _nextCursor = page.nextCursor;
    return page.messages;
  }

  /// Fetches the next older page (cursor = oldest Order already loaded) and
  /// prepends it. No-op if already loading or the server reported no more.
  Future<void> loadMore() async {
    if (_loadingMore || !_hasMore) return;
    final current = state.valueOrNull;
    if (current == null || current.isEmpty) return;

    _loadingMore = true;
    try {
      final client = ref.read(chatApiClientProvider);
      final page = await client.getMessages(arg, beforeOrder: _nextCursor);
      _hasMore = page.hasMore;
      _nextCursor = page.nextCursor;
      if (page.messages.isEmpty) return;

      final existingIds = current.map((m) => m.id).toSet();
      final fresh =
          page.messages.where((m) => !existingIds.contains(m.id)).toList();
      if (fresh.isEmpty) return;
      state = AsyncData([...fresh, ...current]);
    } finally {
      _loadingMore = false;
    }
  }

  void append(ChatMessage message) {
    final current = state.valueOrNull ?? [];
    if (current.any((m) => m.id == message.id)) return;
    state = AsyncData([...current, message]);
  }

  /// Swaps an outbox-queued placeholder (keyed by its local ID) for the real,
  /// server-persisted message once [ChatOutboxService] successfully retries
  /// the send. A no-op if the placeholder isn't in the current list (e.g.
  /// the conversation screen was disposed and rebuilt from scratch, which
  /// already re-fetches from the server and thus includes the real message).
  ///
  /// The real message can already be in the list under its real ID by the
  /// time this runs — the backend echoes `NewMessage` back to the sender
  /// too, so a fast self-echo can beat this method's caller (the HTTP
  /// response). In that case drop the placeholder instead of overwriting,
  /// to avoid two entries sharing the same ID/key. Re-sorts by `order`
  /// afterwards since the placeholder was appended out of chronological
  /// order (see `1 << 30` sort-last hack in ChatTab).
  void replacePending(String localId, ChatMessage realMessage) {
    final current = state.valueOrNull;
    if (current == null) return;
    final index = current.indexWhere((m) => m.id == localId);
    if (index == -1) return;
    final updated = [...current];
    if (updated.any((m) => m.id == realMessage.id)) {
      updated.removeAt(index);
    } else {
      updated[index] = realMessage;
    }
    updated.sort((a, b) => a.order.compareTo(b.order));
    state = AsyncData(updated);
  }
}

final messagesProvider = AsyncNotifierProvider.autoDispose
    .family<MessagesNotifier, List<ChatMessage>, String>(MessagesNotifier.new);
