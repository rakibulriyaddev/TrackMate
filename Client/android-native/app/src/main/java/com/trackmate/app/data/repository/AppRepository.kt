package com.trackmate.app.data.repository

import com.trackmate.app.core.storage.TokenStore
import com.trackmate.app.core.util.JwtClaims
import com.trackmate.app.data.remote.AppApi
import com.trackmate.app.data.remote.dto.AppAuthenticateResponseDto
import com.trackmate.app.data.remote.dto.AuthenticateRequest
import javax.inject.Inject
import javax.inject.Singleton

/** Mirrors the Dart client's `AppVersionService.fetchStartupInfo` call. */
@Singleton
class AppRepository @Inject constructor(
    private val appApi: AppApi,
    private val tokenStore: TokenStore,
) {

    suspend fun checkVersion(): String = appApi.getVersion().version

    /**
     * Splash-screen startup check — the single source of truth for whether
     * the app should land on Home or Login. Persists any rotated tokens the
     * server returns before the caller makes its routing decision.
     */
    suspend fun authenticateOnStartup(): AppAuthenticateResponseDto {
        val accessToken = tokenStore.accessToken
        val refreshToken = tokenStore.refreshToken
        val bearer = accessToken?.let { "Bearer $it" }

        val result = appApi.authenticate(bearer, AuthenticateRequest(refreshToken))

        if (result.isAuthenticated) {
            val newAccessToken = result.accessToken
            val newRefreshToken = result.refreshToken
            if (newAccessToken != null && newRefreshToken != null) {
                tokenStore.saveTokens(newAccessToken, newRefreshToken)
                val userId = JwtClaims.extract(newAccessToken, "UserId") ?: tokenStore.userId ?: ""
                val displayName = JwtClaims.extract(newAccessToken, "Username") ?: tokenStore.displayName ?: ""
                tokenStore.saveIdentity(userId, displayName)
            }
        }

        return result
    }
}
