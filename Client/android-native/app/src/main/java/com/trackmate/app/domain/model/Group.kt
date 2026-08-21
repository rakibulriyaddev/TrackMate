package com.trackmate.app.domain.model

import java.time.Duration
import java.time.Instant

/** A member's last known location, as returned by the API. Mirrors Dart's `MemberLocation`. */
data class MemberLocation(
    val latitude: Double,
    val longitude: Double,
    val updatedAt: Instant? = null,
) {
    /** Returns true if the location was updated within [threshold]. */
    fun isRecent(threshold: Duration = Duration.ofMinutes(5)): Boolean {
        if (updatedAt == null) return false
        return Duration.between(updatedAt, Instant.now()) < threshold
    }
}

/** Roles a member can have inside a group. Mirrors Dart's `GroupRole` enum. */
enum class GroupRole {
    MEMBER,
    ADMIN,
    ;

    companion object {
        /**
         * Maps the raw `GroupMemberRole` wire value (Member = 0, Admin = 2 — see
         * `TrackMate.Domain.Models.Enums.GroupMemberRole`) to this enum, mirroring the
         * Dart client's `GroupMember.roleFromString` fallback-to-Member logic.
         */
        fun fromWireValue(value: Int?): GroupRole = if (value == 2) ADMIN else MEMBER
    }
}

/** Inverse of [GroupRole.fromWireValue] — used when sending a role in a write request body. */
fun GroupRole.toWireValue(): Int = when (this) {
    GroupRole.MEMBER -> 0
    GroupRole.ADMIN -> 2
}

/** A single group member with their role and optional last-known location. Mirrors Dart's `GroupMember`. */
data class GroupMember(
    val userId: String,
    val name: String,
    val role: GroupRole,
    val photoUrl: String? = null,
    val location: MemberLocation? = null,
) {
    val hasLocation: Boolean get() = location != null

    /** True if this member's location was pulled within the last minute. Present-but-stale doesn't count. */
    val isActive: Boolean get() = location?.isRecent(Duration.ofMinutes(1)) ?: false

    val roleLabel: String
        get() = when (role) {
            GroupRole.ADMIN -> "Admin"
            GroupRole.MEMBER -> "Member"
        }

    val initials: String
        get() {
            val parts = name.trim().split(Regex("[\\s_-]+")).filter { it.isNotEmpty() }
            return if (parts.size >= 2) {
                "${parts[0][0]}${parts[1][0]}".uppercase()
            } else if (name.isNotEmpty()) {
                name[0].uppercaseChar().toString()
            } else {
                "?"
            }
        }

    fun copyWithLocation(newLocation: MemberLocation?): GroupMember = copy(location = newLocation)
}

/** A chat group. Mirrors Dart's `Group` domain model. */
data class Group(
    val id: String,
    val name: String,
    val members: List<GroupMember> = emptyList(),
    val avatarUrl: String? = null,
) {
    val memberIds: List<String> get() = members.map { it.userId }

    val membersWithLocation: List<GroupMember> get() = members.filter { it.hasLocation }

    fun applyLocations(locationMap: Map<String, MemberLocation>): Group =
        copy(members = members.map { m -> locationMap[m.userId]?.let(m::copyWithLocation) ?: m })
}
