package com.trackmate.app.data.remote

import com.trackmate.app.core.network.SilentError
import com.trackmate.app.data.remote.dto.EditMessageRequest
import com.trackmate.app.data.remote.dto.MessageDto
import com.trackmate.app.data.remote.dto.MessagesPageDto
import com.trackmate.app.data.remote.dto.ReactionRequest
import com.trackmate.app.data.remote.dto.SendMessageRequest
import com.trackmate.app.data.remote.dto.ThreadPageDto
import okhttp3.MultipartBody
import okhttp3.ResponseBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

/**
 * Retrofit interface for `ChatController` — bound to the [com.trackmate.app.core.network.MainClient]
 * Retrofit instance (Bearer header + 401 auto-refresh via `TokenAuthenticator`), mirroring the Dart
 * client's `ChatApiClient` (which shares the auth `Dio` instance). `GetMessages` has no `[Authorize]`
 * server-side, but sharing the authenticated client is harmless and matches the Dart client's setup.
 */
interface ChatApi {

    @SilentError
    @GET("api/chat/{conversationId}/messages")
    suspend fun getMessages(
        @Path("conversationId") conversationId: String,
        @Query("beforeOrder") beforeOrder: Int? = null,
        @Query("limit") limit: Int = 30,
    ): MessagesPageDto

    @POST("api/chat/{conversationId}/messages")
    suspend fun sendMessage(
        @Path("conversationId") conversationId: String,
        @Body request: SendMessageRequest,
    ): MessageDto

    /** Same endpoint as [sendMessage], marked silent — used only for
     * [com.trackmate.app.data.repository.ChatOutboxRepository]'s automatic background retries,
     * which fail routinely while genuinely offline and shouldn't spam the global error snackbar
     * the way a user-initiated send failure should. */
    @SilentError
    @POST("api/chat/{conversationId}/messages")
    suspend fun sendMessageSilent(
        @Path("conversationId") conversationId: String,
        @Body request: SendMessageRequest,
    ): MessageDto

    /** Sends a voice message: an `audio` file part plus plain form fields. Always silent — every
     * voice send goes through the outbox, which shows its state on the bubble instead. */
    @SilentError
    @Multipart
    @POST("api/chat/{conversationId}/voice-messages")
    suspend fun sendVoiceMessage(
        @Path("conversationId") conversationId: String,
        @Part parts: List<MultipartBody.Part>,
    ): MessageDto

    /** The audio of a voice message (`audio/mp4`). Not silent: the user tapped play. */
    @Streaming
    @GET("api/chat/{conversationId}/messages/{messageId}/voice")
    suspend fun downloadVoice(
        @Path("conversationId") conversationId: String,
        @Path("messageId") messageId: String,
    ): ResponseBody

    /** Tells the sender their voice message was listened to. Idempotent. */
    @SilentError
    @PUT("api/chat/{conversationId}/messages/{messageId}/played")
    suspend fun markVoicePlayed(
        @Path("conversationId") conversationId: String,
        @Path("messageId") messageId: String,
    )

    @SilentError
    @PUT("api/chat/{conversationId}/read")
    suspend fun markAsRead(@Path("conversationId") conversationId: String)

    /** Thread root + a page of its replies (ascending), same cursor contract as [getMessages]. */
    @SilentError
    @GET("api/chat/{conversationId}/threads/{rootId}")
    suspend fun getThread(
        @Path("conversationId") conversationId: String,
        @Path("rootId") rootId: String,
        @Query("beforeOrder") beforeOrder: Int? = null,
        @Query("limit") limit: Int = 30,
    ): ThreadPageDto

    /** Sender-only; returns the updated message (also broadcast as `MessageUpdated`). */
    @PUT("api/chat/{conversationId}/messages/{messageId}")
    suspend fun editMessage(
        @Path("conversationId") conversationId: String,
        @Path("messageId") messageId: String,
        @Body request: EditMessageRequest,
    ): MessageDto

    /** Sender-only delete-for-everyone; returns the placeholder (also broadcast as `MessageUpdated`). */
    @DELETE("api/chat/{conversationId}/messages/{messageId}")
    suspend fun deleteMessage(
        @Path("conversationId") conversationId: String,
        @Path("messageId") messageId: String,
    ): MessageDto

    /** Adds or removes the caller's reaction with one emoji. Idempotent. */
    @PUT("api/chat/{conversationId}/messages/{messageId}/reactions")
    suspend fun setReaction(
        @Path("conversationId") conversationId: String,
        @Path("messageId") messageId: String,
        @Body request: ReactionRequest,
    ): MessageDto
}
