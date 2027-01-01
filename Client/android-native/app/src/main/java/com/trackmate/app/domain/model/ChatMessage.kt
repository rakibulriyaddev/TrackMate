package com.trackmate.app.domain.model

import java.time.Instant

/** Everyone who reacted to a message with one emoji. */
data class MessageReaction(
    val emoji: String,
    val userIds: List<String>,
)

/** A single chat message. */
data class ChatMessage(
    val id: String,
    val conversationId: String,
    val senderId: String,
    val senderName: String,
    val order: Int,
    val text: String?,
    val sentAt: Instant,
    /** True when [senderId] is the sentinel `"system"` id — server-generated join/leave/etc. */
    val isSystem: Boolean = false,
    val replyToMessageId: String? = null,
    /** Snapshot of the quoted message's text. Null while [replyToMessageId] is set means the
     * quoted message was deleted. */
    val replyToMessageContent: String? = null,
    /**
     * True for an outbox-queued message that hasn't reached the server yet (sent while
     * offline) — [id] is a locally generated placeholder, not a real server ID, until the
     * outbox swaps it for the real message.
     */
    val isPending: Boolean = false,
    /** True once every retry attempt has permanently failed (e.g. a 4xx that won't change on
     * retry) — distinct from [isPending], which covers both "still trying" and "permanently
     * gave up" today; this narrows it so the UI can show a real "failed to send" state instead
     * of an indefinite spinner. */
    val isFailed: Boolean = false,
    /**
     * UserIds who have live-acked receipt (server-persisted) — a non-empty list means at
     * least one recipient has it, independent of whether the live "delivered" SignalR event
     * was actually received by this client.
     */
    val deliveredTo: List<String> = emptyList(),
    /** Client-generated id for the logical send attempt, stable across outbox retries — lets a
     * live `NewMessage` echo find-and-replace the matching outbox placeholder directly instead
     * of only ever being dedup'd/replaced by id, and lets the server recognize a retried send
     * that already succeeded. Null for messages loaded that were never sent by this client. */
    val clientMessageId: String? = null,
    /** Deleted for everyone by its sender — rendered as a placeholder; [text] is null. */
    val isDeleted: Boolean = false,
    val editedAt: Instant? = null,
    val reactions: List<MessageReaction> = emptyList(),
    val mentionedUserIds: List<String> = emptyList(),
    /** Set on thread replies only — those never appear in the main stream. */
    val threadRootId: String? = null,
    /** On a thread root: how many replies, and when the latest one was sent. */
    val threadReplyCount: Int = 0,
    val lastThreadReplyAt: Instant? = null,
    /** Set on voice messages only; [text] is then a plain-text label. Null once deleted. */
    val voice: VoiceClip? = null,
) {
    /** True if [senderId] matches the given local user's id — computed per-caller, not stored. */
    fun isMine(currentUserId: String?): Boolean = senderId == currentUserId

    /** Identifies this message to the voice player. Unlike [id] it stays the same when a pending
     * message is swapped for the server's copy, so playback carries on across the swap. */
    val playbackKey: String get() = clientMessageId ?: id

    /** Real server message the user can act on (react, reply, thread, edit, delete). */
    val isActionable: Boolean get() = !isSystem && !isPending && !isFailed && !isDeleted

    companion object {
        const val SYSTEM_SENDER_ID = "system"

        /** Sort-last placeholder order for a locally queued message — mirrors Dart's `1 << 30` hack. */
        const val PENDING_SORT_ORDER = 1 shl 30

        /** Server-side quote/preview snapshot length (`ChatController.PreviewLength`). */
        private const val SNAPSHOT_LENGTH = 100

        /** Truncates like the server does for quote snapshots, so local patches match a refetch. */
        fun snapshotOf(text: String?): String? =
            if (text != null && text.length > SNAPSHOT_LENGTH) text.take(SNAPSHOT_LENGTH) + "…" else text
    }
}

/**
 * Applies a server-pushed or locally-returned update of [updated] to a message list: replaces
 * the message with the same id (if present) and refreshes the quote snapshot on every message
 * quoting it — mirroring what the server already did to those documents, so the list matches a
 * refetch without one. Messages not in the list are not added.
 */
fun List<ChatMessage>.applyMessageUpdate(updated: ChatMessage): List<ChatMessage> {
    val snapshot = if (updated.isDeleted) null else ChatMessage.snapshotOf(updated.text)
    return map { message ->
        when {
            message.id == updated.id -> updated
            message.replyToMessageId == updated.id -> message.copy(replyToMessageContent = snapshot)
            else -> message
        }
    }
}
