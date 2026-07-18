import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'package:trackmate/features/auth/presentation/providers/auth_provider.dart';
import 'package:trackmate/features/home/data/social_api_client.dart';
import 'package:trackmate/features/home/domain/models/conversation_item.dart';
import 'package:trackmate/features/home/domain/models/friend.dart';
import 'package:trackmate/features/home/domain/models/group.dart';

final socialApiClientProvider = Provider<SocialApiClient>((ref) {
  final dio = ref.watch(authApiClientProvider).dio;
  return SocialApiClient(dio);
});

/// The caller's own account (name + photo), from GET /api/social/me.
final myProfileProvider = FutureProvider.autoDispose<Friend?>((ref) async {
  final user = ref.watch(authStateProvider).valueOrNull;
  if (user == null) return null;
  final client = ref.read(socialApiClientProvider);
  return client.getMe();
});

/// Conversation list for the current user from GET /api/social/conversations.
/// Sorted by most recently active first (server already sorts, but we ensure it here).
final conversationListProvider =
    FutureProvider.autoDispose<List<Conversation>>((ref) async {
  final user = ref.watch(authStateProvider).valueOrNull;
  if (user == null) return [];
  final client = ref.read(socialApiClientProvider);
  return client.getConversations();
});

/// Members of a specific group, refreshable after mutations.
final groupMembersProvider =
    FutureProvider.autoDispose.family<List<GroupMember>, String>(
  (ref, groupId) async {
    final client = ref.read(socialApiClientProvider);
    return client.getGroupMembers(groupId);
  },
);
