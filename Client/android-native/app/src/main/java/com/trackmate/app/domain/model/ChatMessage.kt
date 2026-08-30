package com.trackmate.app.domain.model

import java.time.Instant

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
    val replyToMessageContent: String? = null,
    /**
     * True for an outbox-queued message that hasn't reached the server yet (sent while
     * offline) — [id] is a locally generated placeholder, not a real server ID, until the
     * (Phase 5) outbox swaps it for the real message. Always false in Phase 4 — no outbox yet.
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
     * (Phase 5) was actually received by this client.
     */
    val deliveredTo: List<String> = emptyList(),
    /** Client-generated id for the logical send attempt, stable across outbox retries — lets a
     * live `NewMessage` echo find-and-replace the matching outbox placeholder directly instead
     * of only ever being dedup'd/replaced by id, and lets the server recognize a retried send
     * that already succeeded. Null for messages loaded that were never sent by this client. */
    val clientMessageId: String? = null,
) {
    /** True if [senderId] matches the given local user's id — computed per-caller, not stored. */
    fun isMine(currentUserId: String?): Boolean = senderId == currentUserId

    companion object {
        const val SYSTEM_SENDER_ID = "system"

        /** Sort-last placeholder order for a locally queued message — mirrors Dart's `1 << 30` hack. */
        const val PENDING_SORT_ORDER = 1 shl 30
    }
}
