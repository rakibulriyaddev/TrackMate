package com.trackmate.app.data.repository

import com.trackmate.app.core.network.RateLimitedException
import com.trackmate.app.core.storage.TokenStore
import com.trackmate.app.core.util.JwtClaims
import com.trackmate.app.data.remote.AuthApi
import com.trackmate.app.data.remote.dto.RefreshRequest
import com.trackmate.app.data.remote.dto.SignInRequest
import com.trackmate.app.domain.model.AuthUser
import com.trackmate.app.ui.auth.GoogleSignInHelper
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Mirrors the Dart client's `AuthRepository`. Sign-in/refresh talk to the
 * refresh-only [AuthApi] binding directly (see `NetworkModule`) — this class
 * owns persisting tokens/identity to [TokenStore], `TokenAuthenticator` only
 * ever performs the *retry* path for 401s on other APIs.
 */
@Singleton
class AuthRepository @Inject constructor(
    private val authApi: AuthApi,
    private val tokenStore: TokenStore,
    private val googleSignInHelper: GoogleSignInHelper,
) {

    /**
     * Only [AuthUser.token]/[AuthUser.refreshToken] are load-bearing.
     * displayName/userId are re-derived from the token's own claims if
     * missing from storage (partial write, pre-upgrade schema) rather than
     * treating the whole user as logged out.
     */
    fun getStoredUser(): AuthUser? {
        val token = tokenStore.accessToken
        val refreshToken = tokenStore.refreshToken
        if (token == null || refreshToken == null) return null

        val displayName = tokenStore.displayName
            ?: JwtClaims.extract(token, "Username")
            ?: ""
        val userId = tokenStore.userId
            ?: JwtClaims.extract(token, "UserId")
            ?: ""

        return AuthUser(userId = userId, displayName = displayName, token = token, refreshToken = refreshToken)
    }

    suspend fun signInWithGoogle(idToken: String): AuthUser {
        val response = authApi.signInWithOAuth(SignInRequest(provider = "google", idToken = idToken))
        if (response.code() == 429) throw RateLimitedException()
        if (!response.isSuccessful) {
            throw Exception("Sign-in failed (HTTP ${response.code()})")
        }
        val tokens = response.body() ?: throw Exception("Sign-in response missing tokens")
        return handleTokens(tokens.accessToken, tokens.refreshToken)
    }

    /** Explicit refresh path (used by SplashViewModel/AppRepository), not the Authenticator's retry path. */
    suspend fun refresh(): AuthUser {
        val storedRefreshToken = tokenStore.refreshToken ?: throw Exception("No refresh token stored")
        val response = authApi.refresh(RefreshRequest(storedRefreshToken))
        if (response.code() == 429) throw RateLimitedException()
        if (!response.isSuccessful) {
            tokenStore.clear()
            throw Exception("Refresh failed (HTTP ${response.code()})")
        }
        val tokens = response.body() ?: throw Exception("Refresh response missing tokens")
        return handleTokens(tokens.accessToken, tokens.refreshToken)
    }

    suspend fun logout() {
        googleSignInHelper.signOut()
        tokenStore.clear()
    }

    private fun handleTokens(accessToken: String, refreshToken: String): AuthUser {
        val userId = JwtClaims.extract(accessToken, "UserId") ?: ""
        val displayName = JwtClaims.extract(accessToken, "Username") ?: ""

        tokenStore.saveTokens(accessToken, refreshToken)
        tokenStore.saveIdentity(userId, displayName)

        return AuthUser(userId = userId, displayName = displayName, token = accessToken, refreshToken = refreshToken)
    }
}
