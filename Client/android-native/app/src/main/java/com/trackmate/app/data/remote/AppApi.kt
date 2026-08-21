package com.trackmate.app.data.remote

import com.trackmate.app.data.remote.dto.AppAuthenticateResponseDto
import com.trackmate.app.data.remote.dto.AppVersionDto
import com.trackmate.app.data.remote.dto.AuthenticateRequest
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST

interface AppApi {
    @GET("api/app/version")
    suspend fun getVersion(): AppVersionDto

    /**
     * Splash-screen startup check. Bearer header carries the (possibly expired)
     * access token; body carries the refresh token. Server silently rotates and
     * returns fresh tokens if needed — this is the single source of truth for
     * whether the app should land on Home or Login.
     */
    @POST("api/app/authenticate")
    suspend fun authenticate(
        @Header("Authorization") bearerToken: String?,
        @Body request: AuthenticateRequest,
    ): AppAuthenticateResponseDto
}
