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
    @SerialName("isDeleted") val isDeleted: Boolean = false,
    @SerialName("editedAt") val editedAt: String? = null,
    @SerialName("reactions") val reactions: List<ReactionDto> = emptyList(),
    @SerialName("mentionedUserIds") val mentionedUserIds: List<String> = emptyList(),
    /** Set on thread replies only. */
    @SerialName("threadRootId") val threadRootId: String? = null,
    /** On a thread root: reply count and the latest reply's time. */
    @SerialName("threadReplyCount") val threadReplyCount: Int = 0,
    @SerialName("lastThreadReplyAt") val lastThreadReplyAt: String? = null,
    /** Set on voice messages only. */
    @SerialName("voice") val voice: VoiceDto? = null,
)

/** Mirrors `TrackMate.Domain.DTOs.VoiceDto`. */
@Serializable
data class VoiceDto(
    @SerialName("durationMs") val durationMs: Int = 0,
    @SerialName("waveform") val waveform: List<Int> = emptyList(),
    @SerialName("playedBy") val playedBy: List<String> = emptyList(),
)

/** Mirrors `TrackMate.Domain.DTOs.ReactionDto` — everyone who reacted with one emoji. */
@Serializable
data class ReactionDto(
    @SerialName("emoji") val emoji: String,
    @SerialName("userIds") val userIds: List<String> = emptyList(),
)

/** Mirrors `TrackMate.Domain.DTOs.ThreadPageDto` — response of `GET /api/chat/{cid}/threads/{rootId}`. */
@Serializable
data class ThreadPageDto(
    @SerialName("root") val root: MessageDto,
    @SerialName("replies") val replies: List<MessageDto> = emptyList(),
    @SerialName("hasMore") val hasMore: Boolean = false,
    @SerialName("nextCursor") val nextCursor: Int? = null,
)

/** Request body for `PUT /api/chat/{conversationId}/messages/{messageId}`. */
@Serializable
data class EditMessageRequest(
    @SerialName("text") val text: String,
    @SerialName("mentionedUserIds") val mentionedUserIds: List<String> = emptyList(),
)

/** Request body for `PUT /api/chat/{conversationId}/messages/{messageId}/reactions`. */
@Serializable
data class ReactionRequest(
    @SerialName("emoji") val emoji: String,
    @SerialName("add") val add: Boolean,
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
    /** Posts this as a reply in the thread under that main-stream message. */
    @SerialName("threadRootId") val threadRootId: String? = null,
    @SerialName("mentionedUserIds") val mentionedUserIds: List<String> = emptyList(),
)
