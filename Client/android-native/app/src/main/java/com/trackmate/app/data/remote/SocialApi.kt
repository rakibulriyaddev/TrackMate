package com.trackmate.app.data.remote

import com.trackmate.app.core.network.SilentError
import com.trackmate.app.data.remote.dto.BulkAddMembersRequest
import com.trackmate.app.data.remote.dto.ConversationDto
import com.trackmate.app.data.remote.dto.CreateGroupRequest
import com.trackmate.app.data.remote.dto.FriendDto
import com.trackmate.app.data.remote.dto.GroupDto
import com.trackmate.app.data.remote.dto.GroupMemberDto
import com.trackmate.app.data.remote.dto.NearbyUserDto
import com.trackmate.app.data.remote.dto.StartDmRequest
import com.trackmate.app.data.remote.dto.UpdateLocationRequest
import com.trackmate.app.data.remote.dto.UpdateMemberRoleRequest
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Retrofit interface for `SocialController` — bound to the [com.trackmate.app.core.network.MainClient]
 * Retrofit instance (Bearer header + 401 auto-refresh via `TokenAuthenticator`), mirroring
 * the Dart client's `SocialApiClient` (which shares the auth `Dio` instance).
 *
 * Write endpoints (create group, member management, DM, location) are defined now for
 * completeness but have no UI callers yet — those land in Phase 3.
 */
interface SocialApi {

    @SilentError
    @GET("api/social/me")
    suspend fun getMe(): FriendDto

    @GET("api/social/users/search")
    suspend fun searchUsers(@Query("q") query: String): List<FriendDto>

    @SilentError
    @GET("api/social/users/nearby")
    suspend fun getNearbyUsers(): List<NearbyUserDto>

    @SilentError
    @GET("api/social/conversations")
    suspend fun getConversations(): List<ConversationDto>

    @POST("api/social/conversations/dm")
    suspend fun startDm(@Body request: StartDmRequest): ConversationDto

    @SilentError
    @GET("api/social/conversations/{conversationId}/location")
    suspend fun getDmLocation(@Path("conversationId") conversationId: String): List<GroupMemberDto>

    @GET("api/social/groups")
    suspend fun getGroups(): List<GroupDto>

    @SilentError
    @GET("api/social/groups/{id}")
    suspend fun getGroup(@Path("id") id: String): GroupDto

    @POST("api/social/groups")
    suspend fun createGroup(@Body request: CreateGroupRequest): GroupDto

    @SilentError
    @GET("api/social/groups/{id}/members")
    suspend fun getGroupMembers(@Path("id") id: String): List<GroupMemberDto>

    @POST("api/social/groups/{id}/members")
    suspend fun bulkAddMembers(
        @Path("id") id: String,
        @Body request: BulkAddMembersRequest,
    ): GroupDto

    @PUT("api/social/groups/{id}/members/{userId}")
    suspend fun updateMemberRole(
        @Path("id") id: String,
        @Path("userId") userId: String,
        @Body request: UpdateMemberRoleRequest,
    ): GroupMemberDto

    @DELETE("api/social/groups/{id}/members/{userId}")
    suspend fun removeMember(@Path("id") id: String, @Path("userId") userId: String)

    // Silent: called from the background LocationForegroundService every 30 s — a transient
    // failure (429 rate limit, 5xx, offline) must not pop a snackbar; the next tick retries.
    @SilentError
    @PUT("api/social/location")
    suspend fun updateLocation(@Body request: UpdateLocationRequest)
}
