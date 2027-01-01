package com.trackmate.app.data.repository

import com.trackmate.app.data.remote.ChatApi
import com.trackmate.app.data.remote.dto.EditMessageRequest
import com.trackmate.app.data.remote.dto.MessageDto
import com.trackmate.app.data.remote.dto.ReactionRequest
import com.trackmate.app.data.remote.dto.SendMessageRequest
import com.trackmate.app.domain.model.ChatMessage
import com.trackmate.app.domain.model.MessageReaction
import com.trackmate.app.domain.model.VoiceClip
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/** One page of a cursor-paginated conversation history fetch. Mirrors Dart's `ChatMessagesPage`. */
data class ChatMessagesPage(
    val messages: List<ChatMessage>,
    val hasMore: Boolean,
    val nextCursor: Int?,
    /** DM peer's current read watermark (null for groups) — lets the seen tick be accurate as
     * soon as this page loads instead of waiting for the first live `MessagesRead` event. */
    val peerLastReadMessageOrder: Int? = null,
)

/** A thread's root message plus one page of its replies (ascending). */
data class ThreadPage(
    val root: ChatMessage,
    val replies: List<ChatMessage>,
    val hasMore: Boolean,
    val nextCursor: Int?,
)

/**
 * Wraps [ChatApi], mapping DTOs to domain models. Mirrors the Dart client's `ChatApiClient`.
 */
@Singleton
class ChatRepository @Inject constructor(
    private val chatApi: ChatApi,
) {

    /**
     * Fetches a page of main-stream messages, newest-first cursor pagination. Pass [beforeOrder]
     * (the previous page's `nextCursor`) to load the next older page. Returned messages are
     * ascending (oldest first). Thread replies are never included — see [getThread].
     */
    suspend fun getMessages(
        conversationId: String,
        beforeOrder: Int? = null,
        limit: Int = 30,
    ): ChatMessagesPage {
        val dto = chatApi.getMessages(conversationId, beforeOrder, limit)
        return ChatMessagesPage(
            messages = dto.messages.map { it.toDomain() },
            hasMore = dto.hasMore,
            nextCursor = dto.nextCursor,
            peerLastReadMessageOrder = dto.peerLastReadMessageOrder,
        )
    }

    suspend fun getThread(
        conversationId: String,
        rootId: String,
        beforeOrder: Int? = null,
        limit: Int = 30,
    ): ThreadPage {
        val dto = chatApi.getThread(conversationId, rootId, beforeOrder, limit)
        return ThreadPage(
            root = dto.root.toDomain(),
            replies = dto.replies.map { it.toDomain() },
            hasMore = dto.hasMore,
            nextCursor = dto.nextCursor,
        )
    }

    /**
     * Sends a message. [clientMessageId], when provided, is stable across the caller's own
     * retries of the same logical send — the server uses it to recognize an ambiguous-timeout
     * retry that already succeeded and return the original message instead of a duplicate.
     * [threadRootId] posts it as a thread reply instead of into the main stream.
     * [silent] suppresses [com.trackmate.app.core.network.GlobalErrorInterceptor]'s snackbar —
     * set by [ChatOutboxRepository]'s automatic background retries, never by a user-initiated
     * send.
     */
    suspend fun sendMessage(
        conversationId: String,
        text: String,
        replyToMessageId: String? = null,
        clientMessageId: String? = null,
        threadRootId: String? = null,
        mentionedUserIds: List<String> = emptyList(),
        silent: Boolean = false,
    ): ChatMessage {
        val request = SendMessageRequest(
            text = text,
            replyToMessageId = replyToMessageId,
            clientMessageId = clientMessageId,
            threadRootId = threadRootId,
            mentionedUserIds = mentionedUserIds,
        )
        val dto = if (silent) chatApi.sendMessageSilent(conversationId, request) else chatApi.sendMessage(conversationId, request)
        return dto.toDomain()
    }

    /** Sends the recording in [file] as a voice message; the other arguments work as in
     * [sendMessage]. */
    suspend fun sendVoiceMessage(
        conversationId: String,
        file: File,
        durationMs: Int,
        waveform: List<Int>,
        replyToMessageId: String?,
        clientMessageId: String,
        threadRootId: String?,
    ): ChatMessage {
        val fields = listOfNotNull(
            "durationMs" to durationMs.toString(),
            "waveform" to waveform.joinToString(","),
            "clientMessageId" to clientMessageId,
            replyToMessageId?.let { "replyToMessageId" to it },
            threadRootId?.let { "threadRootId" to it },
        ).map { (name, value) -> MultipartBody.Part.createFormData(name, value) }
        val audio = MultipartBody.Part.createFormData("audio", "voice.m4a", file.asRequestBody(VoiceMediaType))
        return chatApi.sendVoiceMessage(conversationId, fields + audio).toDomain()
    }

    suspend fun markVoicePlayed(conversationId: String, messageId: String) {
        chatApi.markVoicePlayed(conversationId, messageId)
    }

    suspend fun editMessage(
        conversationId: String,
        messageId: String,
        text: String,
        mentionedUserIds: List<String>,
    ): ChatMessage = chatApi.editMessage(conversationId, messageId, EditMessageRequest(text, mentionedUserIds)).toDomain()

    suspend fun deleteMessage(conversationId: String, messageId: String): ChatMessage =
        chatApi.deleteMessage(conversationId, messageId).toDomain()

    suspend fun setReaction(conversationId: String, messageId: String, emoji: String, add: Boolean): ChatMessage =
        chatApi.setReaction(conversationId, messageId, ReactionRequest(emoji, add)).toDomain()

    suspend fun markAsRead(conversationId: String) {
        chatApi.markAsRead(conversationId)
    }

    private fun MessageDto.toDomain(): ChatMessage = toDomainMessage()

    private companion object {
        val VoiceMediaType = "audio/mp4".toMediaType()
    }
}

/**
 * Maps a wire [MessageDto] to the domain [ChatMessage] model. Top-level (not a private member
 * of [ChatRepository]) so [com.trackmate.app.data.realtime.ChatHubClient]'s live `NewMessage`
 * events and the REST fetch/send paths share exactly one mapping — no second copy to drift.
 */
fun MessageDto.toDomainMessage(): ChatMessage = ChatMessage(
    id = id,
    conversationId = conversationId,
    senderId = senderId,
    senderName = senderName.ifEmpty { senderId },
    order = order,
    text = text,
    sentAt = sentAt?.let(::parseInstantOrNull) ?: Instant.now(),
    isSystem = senderId == ChatMessage.SYSTEM_SENDER_ID,
    replyToMessageId = replyToMessageId,
    replyToMessageContent = replyToMessageContent,
    deliveredTo = deliveredTo,
    clientMessageId = clientMessageId,
    isDeleted = isDeleted,
    editedAt = editedAt?.let(::parseInstantOrNull),
    reactions = reactions.map { MessageReaction(it.emoji, it.userIds) },
    mentionedUserIds = mentionedUserIds,
    threadRootId = threadRootId,
    threadReplyCount = threadReplyCount,
    lastThreadReplyAt = lastThreadReplyAt?.let(::parseInstantOrNull),
    voice = voice?.let { VoiceClip(it.durationMs, it.waveform, it.playedBy) },
)

private fun parseInstantOrNull(raw: String): Instant? = try {
    Instant.parse(raw)
} catch (_: Exception) {
    null
}
