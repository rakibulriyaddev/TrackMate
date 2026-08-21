package com.trackmate.app.domain.model

import java.time.Duration
import java.time.Instant

/**
 * A conversation entry as returned by `GET /api/social/conversations`.
 * Mirrors the Dart client's `Conversation` domain model 1:1.
 */
data class Conversation(
    val conversationId: String,
    val title: String,
    val updatedAt: Instant,
    val photoUrl: String? = null,
    val lastMessagePreview: String? = null,
    val unreadCount: Int = 0,
    val lastReadMessageOrder: Int = 0,
    val totalMessages: Int = 0,
    val isMuted: Boolean = false,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val isGroup: Boolean = false,
    val groupId: String? = null,
    /** DM peer's last location fix — null for groups or if the peer has never shared their location. */
    val peerLastLocationAt: Instant? = null,
    /** DM peer's own read cursor — null for groups. Used to derive "seen" ticks on outgoing messages. */
    val peerLastReadMessageOrder: Int? = null,
) {
    val hasUnread: Boolean get() = unreadCount > 0

    /** True if the DM peer's location was pulled within the last minute. Present-but-stale doesn't count. */
    val isActive: Boolean
        get() = peerLastLocationAt != null &&
            Duration.between(peerLastLocationAt, Instant.now()) < Duration.ofMinutes(1)

    val avatarInitial: String
        get() = if (title.isNotEmpty()) title[0].uppercaseChar().toString() else "?"
}
