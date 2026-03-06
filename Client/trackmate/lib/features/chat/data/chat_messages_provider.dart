import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'package:trackmate/features/auth/presentation/providers/auth_provider.dart';
import 'package:trackmate/features/chat/data/chat_api_client.dart';
import 'package:trackmate/features/chat/domain/chat_message.dart';

final chatApiClientProvider = Provider<ChatApiClient>((ref) {
  final dio = ref.read(authApiClientProvider).dio;
  return ChatApiClient(dio);
});

/// Messages for a conversation. Invalidated after sending a new message.
final messagesProvider = FutureProvider.autoDispose
    .family<List<ChatMessage>, String>((ref, conversationId) async {
  final client = ref.read(chatApiClientProvider);
  return client.getMessages(conversationId);
});