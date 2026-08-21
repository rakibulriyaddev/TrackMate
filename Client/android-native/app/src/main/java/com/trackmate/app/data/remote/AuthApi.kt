package com.trackmate.app.data.remote

import com.trackmate.app.data.remote.dto.AuthTokensDto
import com.trackmate.app.data.remote.dto.RefreshRequest
import com.trackmate.app.data.remote.dto.SignInRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

/**
 * Auth endpoints. Both are rate-limited 5/min/IP server-side (`[EnableRateLimiting("login")]`)
 * — callers must inspect the raw `Response` for HTTP 429 and surface it distinctly rather than
 * treating it as a generic failure (see `AuthRepository`).
 */
interface AuthApi {
    @POST("api/auth/signin/oauth")
    suspend fun signInWithOAuth(@Body request: SignInRequest): Response<AuthTokensDto>

    @POST("api/auth/refresh")
    suspend fun refresh(@Body request: RefreshRequest): Response<AuthTokensDto>
}
