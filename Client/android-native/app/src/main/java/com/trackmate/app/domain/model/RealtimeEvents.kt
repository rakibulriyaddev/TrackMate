package com.trackmate.app.domain.model

/**
 * Broadcast when a conversation member reads up to [lastReadMessageOrder] — lets the sender's
 * client flip their own messages' ticks to "seen". Mirrors the Dart client's `MessagesReadEvent`
 * (`signal_r_service.dart`).
 */
data class MessagesReadEvent(
    val conversationId: String,
    val userId: String,
    val lastReadMessageOrder: Int,
)

/**
 * Broadcast to a sender once a recipient's client has live-acked receipt of [messageId] (via
 * `AckDelivered`) — lets the sender's client flip that message's tick to "delivered". Mirrors
 * the Dart client's `MessageDeliveredEvent`.
 */
data class MessageDeliveredEvent(
    val conversationId: String,
    val messageId: String,
)
