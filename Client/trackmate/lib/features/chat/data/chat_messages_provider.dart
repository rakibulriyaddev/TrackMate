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
  @override
  Future<List<ChatMessage>> build(String arg) async {
    final client = ref.read(chatApiClientProvider);
    return client.getMessages(arg);
  }

  void append(ChatMessage message) {
    final current = state.valueOrNull ?? [];
    if (current.any((m) => m.id == message.id)) return;
    state = AsyncData([...current, message]);
  }
}

final messagesProvider = AsyncNotifierProvider.autoDispose
    .family<MessagesNotifier, List<ChatMessage>, String>(MessagesNotifier.new);
