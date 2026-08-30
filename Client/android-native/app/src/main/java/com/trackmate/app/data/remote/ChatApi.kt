package com.trackmate.app.data.remote

import com.trackmate.app.core.network.SilentError
import com.trackmate.app.data.remote.dto.MessageDto
import com.trackmate.app.data.remote.dto.MessagesPageDto
import com.trackmate.app.data.remote.dto.SendMessageRequest
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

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

    @SilentError
    @PUT("api/chat/{conversationId}/read")
    suspend fun markAsRead(@Path("conversationId") conversationId: String)
}
