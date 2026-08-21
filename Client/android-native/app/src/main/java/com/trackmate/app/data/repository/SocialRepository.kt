package com.trackmate.app.data.repository

import com.trackmate.app.data.remote.SocialApi
import com.trackmate.app.data.remote.dto.BulkAddMembersRequest
import com.trackmate.app.data.remote.dto.ConversationDto
import com.trackmate.app.data.remote.dto.CreateGroupRequest
import com.trackmate.app.data.remote.dto.GroupDto
import com.trackmate.app.data.remote.dto.GroupMemberDto
import com.trackmate.app.data.remote.dto.LocationDto
import com.trackmate.app.data.remote.dto.StartDmRequest
import com.trackmate.app.data.remote.dto.UpdateLocationRequest
import com.trackmate.app.data.remote.dto.UpdateMemberRoleRequest
import com.trackmate.app.domain.model.Conversation
import com.trackmate.app.domain.model.Friend
import com.trackmate.app.domain.model.Group
import com.trackmate.app.domain.model.GroupMember
import com.trackmate.app.domain.model.GroupRole
import com.trackmate.app.domain.model.MemberLocation
import com.trackmate.app.domain.model.NearbyUser
import com.trackmate.app.domain.model.toWireValue
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Wraps [SocialApi], mapping DTOs to domain models. Mirrors the Dart client's
 * `SocialApiClient` + `social_data_provider.dart` combined.
 */
@Singleton
class SocialRepository @Inject constructor(
    private val socialApi: SocialApi,
) {

    suspend fun getMe(): Friend? {
        val dto = socialApi.getMe()
        return Friend(
            id = dto.id,
            name = dto.name,
            fullName = dto.fullName,
            photoUrl = dto.photoUrl,
            isOnline = dto.isOnline,
        )
    }

    suspend fun getConversations(): List<Conversation> =
        socialApi.getConversations().map { it.toDomain() }

    suspend fun searchUsers(query: String): List<Friend> =
        socialApi.searchUsers(query).map {
            Friend(id = it.id, name = it.name, fullName = it.fullName, photoUrl = it.photoUrl, isOnline = it.isOnline)
        }

    suspend fun getNearbyUsers(): List<NearbyUser> =
        socialApi.getNearbyUsers().map {
            NearbyUser(
                id = it.id,
                name = it.name,
                fullName = it.fullName,
                photoUrl = it.photoUrl,
                distanceMeters = it.distanceMeters,
            )
        }

    suspend fun getGroups(): List<Group> = socialApi.getGroups().map { it.toDomain() }

    suspend fun getGroup(id: String): Group = socialApi.getGroup(id).toDomain()

    suspend fun getGroupMembers(groupId: String): List<GroupMember> =
        socialApi.getGroupMembers(groupId).map { it.toDomain() }

    /** Returns [me, peer] with their live locations for a DM conversation. */
    suspend fun getDmLocation(conversationId: String): List<GroupMember> =
        socialApi.getDmLocation(conversationId).map { it.toDomain() }

    // ─── Write paths (Phase 3) ──────────────────────────────────────────────

    suspend fun startDm(targetUserId: String): Conversation =
        socialApi.startDm(StartDmRequest(targetUserId = targetUserId)).toDomain()

    suspend fun createGroup(name: String, memberUserIds: List<String> = emptyList()): Group =
        socialApi.createGroup(CreateGroupRequest(name = name, memberUserIds = memberUserIds)).toDomain()

    suspend fun bulkAddMembers(
        groupId: String,
        userIds: List<String>,
        role: GroupRole = GroupRole.MEMBER,
    ): Group = socialApi.bulkAddMembers(
        groupId,
        BulkAddMembersRequest(memberUserIds = userIds, role = role.toWireValue()),
    ).toDomain()

    suspend fun updateMemberRole(groupId: String, userId: String, role: GroupRole): GroupMember =
        socialApi.updateMemberRole(groupId, userId, UpdateMemberRoleRequest(role = role.toWireValue())).toDomain()

    suspend fun removeMember(groupId: String, userId: String) {
        socialApi.removeMember(groupId, userId)
    }

    /**
     * Upserts the signed-in user's own live location — mirrors the Dart client's
     * `SocialApiClient.updateLocation` (called every 30s by the location foreground service).
     */
    suspend fun updateLocation(latitude: Double, longitude: Double, accuracy: Double) {
        socialApi.updateLocation(UpdateLocationRequest(latitude = latitude, longitude = longitude, accuracy = accuracy))
    }

    private fun ConversationDto.toDomain(): Conversation = Conversation(
        conversationId = conversationId,
        title = title,
        updatedAt = updatedAt?.let(::parseInstantOrNow) ?: Instant.now(),
        photoUrl = photoUrl,
        lastMessagePreview = lastMessagePreview,
        unreadCount = unreadCount,
        lastReadMessageOrder = lastReadMessageOrder,
        totalMessages = totalMessages,
        isMuted = isMuted,
        isPinned = isPinned,
        isArchived = isArchived,
        isGroup = isGroup,
        groupId = groupId,
        peerLastLocationAt = peerLastLocationAt?.let(::parseInstantOrNull),
        peerLastReadMessageOrder = peerLastReadMessageOrder,
    )

    private fun GroupDto.toDomain(): Group = Group(
        id = id,
        name = name,
        members = members.map { it.toDomain() },
    )

    private fun GroupMemberDto.toDomain(): GroupMember = GroupMember(
        userId = userId,
        name = name ?: userId,
        photoUrl = photoUrl,
        role = GroupRole.fromWireValue(role),
        location = location?.toDomain(),
    )

    private fun LocationDto.toDomain(): MemberLocation = MemberLocation(
        latitude = latitude,
        longitude = longitude,
        updatedAt = updatedAt?.let(::parseInstantOrNull),
    )

    private fun parseInstantOrNow(raw: String): Instant = parseInstantOrNull(raw) ?: Instant.now()

    private fun parseInstantOrNull(raw: String): Instant? = try {
        Instant.parse(raw)
    } catch (_: Exception) {
        null
    }
}
