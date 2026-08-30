package com.trackmate.app.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Mirrors `TrackMate.Domain.DTOs.MessageDto` — one chat message, as returned by
 * `GET /api/chat/{conversationId}/messages` and `POST .../messages`. Wire format is
 * camelCase (System.Text.Json default), same convention as `SocialDtos.kt`.
 */
@Serializable
data class MessageDto(
    @SerialName("id") val id: String,
    @SerialName("conversationId") val conversationId: String,
    @SerialName("senderId") val senderId: String,
    @SerialName("senderName") val senderName: String,
    @SerialName("order") val order: Int = 0,
    @SerialName("text") val text: String? = null,
    @SerialName("replyToMessageId") val replyToMessageId: String? = null,
    @SerialName("replyToMessageContent") val replyToMessageContent: String? = null,
    @SerialName("sentAt") val sentAt: String? = null,
    @SerialName("deliveredTo") val deliveredTo: List<String> = emptyList(),
    @SerialName("clientMessageId") val clientMessageId: String? = null,
)

/**
 * Mirrors `TrackMate.Domain.DTOs.MessagesPageDto` — response of
 * `GET /api/chat/{conversationId}/messages`. `messages` is ascending (oldest first);
 * `nextCursor` is the `Order` to pass as `beforeOrder` to fetch the next older page.
 */
@Serializable
data class MessagesPageDto(
    @SerialName("messages") val messages: List<MessageDto> = emptyList(),
    @SerialName("hasMore") val hasMore: Boolean = false,
    @SerialName("nextCursor") val nextCursor: Int? = null,
    @SerialName("peerLastReadMessageOrder") val peerLastReadMessageOrder: Int? = null,
)

/** Request body for `POST /api/chat/{conversationId}/messages`. */
@Serializable
data class SendMessageRequest(
    @SerialName("text") val text: String,
    @SerialName("replyToMessageId") val replyToMessageId: String? = null,
    /** Stable across retries of the same logical send — lets the server recognize an
     * ambiguous-timeout retry that actually already succeeded and return the original message
     * instead of creating a duplicate. */
    @SerialName("clientMessageId") val clientMessageId: String? = null,
)
