import 'package:dio/dio.dart';

import '../../../core/constants/api_constants.dart';
import '../domain/models/conversation_item.dart';
import '../domain/models/friend.dart';
import '../domain/models/group.dart';
import '../domain/models/nearby_user.dart';

/// API client for conversations and groups. Uses the same Dio as auth (token set after login).
class SocialApiClient {
  SocialApiClient(this._dio);

  final Dio _dio;

  // ─── Conversations ─────────────────────────────────────────────────────────

  Future<List<Conversation>> getConversations() async {
    final response = await _dio.get(
      ApiConstants.conversationsPath,
      options: Options(extra: {'silent': true}),
    );
    final list = response.data as List<dynamic>? ?? [];
    return list
        .map((e) => Conversation.fromJson(e as Map<String, dynamic>))
        .toList();
  }

  // ─── Groups ────────────────────────────────────────────────────────────────

  Future<List<Group>> getGroups() async {
    final response = await _dio.get(ApiConstants.groupsPath);
    final list = response.data as List<dynamic>? ?? [];
    return list.map((e) => _parseGroup(e as Map<String, dynamic>)).toList();
  }

  Future<Group> createGroup({
    required String name,
    List<String>? memberUserIds,
  }) async {
    final response = await _dio.post(
      ApiConstants.groupsPath,
      data: {
        'name': name,
        'memberUserIds': memberUserIds ?? [],
      },
    );
    return _parseGroup(response.data as Map<String, dynamic>);
  }

  // ─── Member management ─────────────────────────────────────────────────────

  Future<List<GroupMember>> getGroupMembers(String groupId) async {
    final response = await _dio.get(
      ApiConstants.groupMembersPath(groupId),
      options: Options(extra: {'silent': true}),
    );
    final list = response.data as List<dynamic>? ?? [];
    return list.map(_parseMember).toList();
  }

  Future<Group> bulkAddMembers(
    String groupId,
    List<String> userIds, {
    GroupRole role = GroupRole.member,
  }) async {
    final response = await _dio.post(
      ApiConstants.groupMembersPath(groupId),
      data: {
        'memberUserIds': userIds,
        'role': role.index,
      },
    );
    return _parseGroup(response.data as Map<String, dynamic>);
  }

  Future<GroupMember> updateMemberRole(
    String groupId,
    String userId,
    GroupRole role,
  ) async {
    final response = await _dio.put(
      ApiConstants.groupMemberPath(groupId, userId),
      data: {'role': role.index},
    );
    return _parseMember(response.data as Map<String, dynamic>);
  }

  Future<void> removeMember(String groupId, String userId) async {
    await _dio.delete(ApiConstants.groupMemberPath(groupId, userId));
  }

  // ─── Own profile ───────────────────────────────────────────────────────────

  Future<Friend?> getMe() async {
    final response = await _dio.get(
      ApiConstants.mePath,
      options: Options(extra: {'silent': true}),
    );
    final m = response.data as Map<String, dynamic>?;
    if (m == null) return null;
    return Friend(
      id: m['id'] as String? ?? '',
      name: m['name'] as String? ?? '',
      fullName: m['fullName'] as String?,
      photoUrl: m['photoUrl'] as String?,
    );
  }

  // ─── User search ───────────────────────────────────────────────────────────

  Future<List<Friend>> searchUsers(String q) async {
    final response = await _dio.get(ApiConstants.searchUsersPath(q));
    final list = response.data as List<dynamic>? ?? [];
    return list.map((e) {
      final m = e as Map<String, dynamic>;
      return Friend(
        id: m['id'] as String? ?? '',
        name: m['name'] as String? ?? '',
        fullName: m['fullName'] as String?,
        photoUrl: m['photoUrl'] as String?,
      );
    }).toList();
  }

  // ─── Nearby users ──────────────────────────────────────────────────────────

  Future<List<NearbyUser>> getNearbyUsers() async {
    final response = await _dio.get(
      ApiConstants.nearbyUsersPath,
      options: Options(extra: {'silent': true}),
    );
    final list = response.data as List<dynamic>? ?? [];
    return list.map((e) {
      final m = e as Map<String, dynamic>;
      return NearbyUser(
        id: m['id'] as String? ?? '',
        name: m['name'] as String? ?? '',
        fullName: m['fullName'] as String?,
        photoUrl: m['photoUrl'] as String?,
        distanceMeters: (m['distanceMeters'] as num?)?.toDouble() ?? 0,
      );
    }).toList();
  }

  // ─── Location ──────────────────────────────────────────────────────────────

  Future<void> updateLocation({
    required double latitude,
    required double longitude,
    required double accuracy,
  }) async {
    await _dio.put(
      ApiConstants.updateLocationPath,
      data: {
        'latitude': latitude,
        'longitude': longitude,
        'accuracy': accuracy,
      },
    );
  }

  // ─── Single group ──────────────────────────────────────────────────────────

  Future<Group> getGroup(String groupId) async {
    final response = await _dio.get(
      ApiConstants.groupPath(groupId),
      options: Options(extra: {'silent': true}),
    );
    return _parseGroup(response.data as Map<String, dynamic>);
  }

  // ─── DM ────────────────────────────────────────────────────────────────────

  Future<Conversation> startDm(String targetUserId) async {
    final response = await _dio.post(
      ApiConstants.startDmPath,
      data: {'targetUserId': targetUserId},
    );
    return Conversation.fromJson(response.data as Map<String, dynamic>);
  }

  /// Returns [me, peer] with their live locations for a DM conversation.
  Future<List<GroupMember>> getDmLocation(String conversationId) async {
    final response = await _dio.get(
      ApiConstants.dmLocationPath(conversationId),
      options: Options(extra: {'silent': true}),
    );
    final list = response.data as List<dynamic>? ?? [];
    return list.map(_parseMember).toList();
  }

  // ─── Parsing helpers ───────────────────────────────────────────────────────

  Group _parseGroup(Map<String, dynamic> e) {
    final membersRaw = e['members'] as List<dynamic>? ?? [];
    return Group(
      id: e['id'] as String? ?? '',
      name: e['name'] as String? ?? '',
      members: membersRaw.map(_parseMember).toList(),
    );
  }

  GroupMember _parseMember(dynamic e) =>
      GroupMember.fromJson(e as Map<String, dynamic>);
}
