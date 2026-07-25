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
  void replacePending(String localId, ChatMessage realMessage) {
    final current = state.valueOrNull;
    if (current == null) return;
    final index = current.indexWhere((m) => m.id == localId);
    if (index == -1) return;
    final updated = [...current];
    updated[index] = realMessage;
    state = AsyncData(updated);
  }
}

final messagesProvider = AsyncNotifierProvider.autoDispose
    .family<MessagesNotifier, List<ChatMessage>, String>(MessagesNotifier.new);
