package com.trackmate.app.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Mirrors `TrackMate.Domain.DTOs.FriendDto` — response shape for
 * `GET /api/social/me` and `GET /api/social/users/search`. Wire format is
 * camelCase (System.Text.Json default, no custom naming policy configured
 * server-side — see `Api/CLAUDE.md`).
 */
@Serializable
data class FriendDto(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("fullName") val fullName: String? = null,
    @SerialName("photoUrl") val photoUrl: String? = null,
    @SerialName("isOnline") val isOnline: Boolean = false,
)

/** Mirrors `TrackMate.Domain.DTOs.NearbyUserDto` — `GET /api/social/users/nearby`. */
@Serializable
data class NearbyUserDto(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("fullName") val fullName: String? = null,
    @SerialName("photoUrl") val photoUrl: String? = null,
    @SerialName("distanceMeters") val distanceMeters: Double = 0.0,
)

/**
 * Mirrors `TrackMate.Domain.DTOs.UserConversationDto` — one entry of
 * `GET /api/social/conversations`.
 */
@Serializable
data class ConversationDto(
    @SerialName("conversationId") val conversationId: String,
    @SerialName("title") val title: String,
    @SerialName("photoUrl") val photoUrl: String? = null,
    @SerialName("lastMessagePreview") val lastMessagePreview: String? = null,
    @SerialName("unreadCount") val unreadCount: Int = 0,
    @SerialName("lastReadMessageOrder") val lastReadMessageOrder: Int = 0,
    @SerialName("totalMessages") val totalMessages: Int = 0,
    @SerialName("updatedAt") val updatedAt: String? = null,
    @SerialName("isMuted") val isMuted: Boolean = false,
    @SerialName("isPinned") val isPinned: Boolean = false,
    @SerialName("isArchived") val isArchived: Boolean = false,
    @SerialName("isGroup") val isGroup: Boolean = false,
    @SerialName("groupId") val groupId: String? = null,
    @SerialName("peerLastLocationAt") val peerLastLocationAt: String? = null,
    @SerialName("peerLastReadMessageOrder") val peerLastReadMessageOrder: Int? = null,
)

/**
 * Mirrors `TrackMate.Domain.DTOs.LocationDto`. `role`/enum fields elsewhere
 * are plain ints — System.Text.Json's default enum serialization, no
 * `JsonStringEnumConverter` configured server-side (checked `Api/`, no
 * `AddJsonOptions`/`JsonSerializerOptions` custom converters exist).
 */
@Serializable
data class LocationDto(
    @SerialName("latitude") val latitude: Double,
    @SerialName("longitude") val longitude: Double,
    @SerialName("accuracy") val accuracy: Double = 0.0,
    @SerialName("updatedAt") val updatedAt: String? = null,
)

/**
 * Mirrors `TrackMate.Domain.DTOs.GroupMemberDto`. `role` is the raw
 * `GroupMemberRole` enum int (Member = 0, Admin = 2) — mapped to the
 * Kotlin `GroupRole` domain enum in `SocialRepository`, mirroring the Dart
 * client's `GroupMember.roleFromString` fallback-to-Member logic.
 */
@Serializable
data class GroupMemberDto(
    @SerialName("userId") val userId: String,
    @SerialName("name") val name: String? = null,
    @SerialName("photoUrl") val photoUrl: String? = null,
    @SerialName("role") val role: Int = 0,
    @SerialName("location") val location: LocationDto? = null,
)

/** Mirrors `TrackMate.Domain.DTOs.GroupDto` — `GET /api/social/groups[/{id}]`. */
@Serializable
data class GroupDto(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("members") val members: List<GroupMemberDto> = emptyList(),
)

/** Request body for `POST /api/social/groups`. */
@Serializable
data class CreateGroupRequest(
    @SerialName("name") val name: String,
    @SerialName("memberUserIds") val memberUserIds: List<String> = emptyList(),
)

/** Request body for `POST /api/social/conversations/dm`. */
@Serializable
data class StartDmRequest(
    @SerialName("targetUserId") val targetUserId: String,
)

/** Request body for `PUT /api/social/location`. */
@Serializable
data class UpdateLocationRequest(
    @SerialName("latitude") val latitude: Double,
    @SerialName("longitude") val longitude: Double,
    @SerialName("accuracy") val accuracy: Double,
)

/** Request body for `POST /api/social/groups/{id}/members`. */
@Serializable
data class BulkAddMembersRequest(
    @SerialName("memberUserIds") val memberUserIds: List<String>,
    @SerialName("role") val role: Int = 0,
)

/** Request body for `PUT /api/social/groups/{id}/members/{userId}`. */
@Serializable
data class UpdateMemberRoleRequest(
    @SerialName("role") val role: Int,
)
