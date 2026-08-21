package com.trackmate.app.core.network

import com.trackmate.app.data.remote.AuthApi
import com.trackmate.app.data.remote.dto.RefreshRequest
import com.trackmate.app.core.storage.TokenStore
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Authenticator
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Refreshes an expired access token on 401 and retries the original request
 * exactly once. Ported from the Dart client's Dio `onError` 401 interceptor,
 * with a correctness fix: a `Mutex` single-flight guard instead of a boolean
 * flag — the boolean version drops a concurrent 401 (returns the *original*
 * failed request unmodified) instead of awaiting the in-flight refresh and
 * retrying with the token it produced.
 *
 * [authApi] here is the refresh-only-client-backed binding — see
 * [NetworkModule] — so this can never recurse into itself on `/api/auth/refresh`.
 */
@Singleton
class TokenAuthenticator @Inject constructor(
    private val tokenStore: TokenStore,
    private val authApi: AuthApi,
    private val authEventBus: AuthEventBus,
) : Authenticator {

    private val mutex = Mutex()

    override fun authenticate(route: Route?, response: Response): Request? {
        // Give up after repeated failures on the same chain to avoid an
        // infinite retry loop (e.g. server keeps 401'ing the "refreshed" token).
        if (responseCount(response) >= 2) return null

        val failedToken = response.request.header("Authorization")?.removePrefix("Bearer ")

        return runBlocking {
            mutex.withLock {
                val currentToken = tokenStore.accessToken

                // Another request already refreshed past the token this one used
                // while we were waiting on the lock — just retry with what's
                // current instead of refreshing again.
                if (currentToken != null && currentToken != failedToken) {
                    return@withLock response.request.newBuilder()
                        .header("Authorization", "Bearer $currentToken")
                        .build()
                }

                val storedRefreshToken = tokenStore.refreshToken
                if (storedRefreshToken == null) {
                    authEventBus.notifyLoggedOut()
                    return@withLock null
                }

                try {
                    val refreshResponse = authApi.refresh(RefreshRequest(storedRefreshToken))
                    when {
                        refreshResponse.isSuccessful && refreshResponse.body() != null -> {
                            val tokens = refreshResponse.body()!!
                            tokenStore.saveTokens(tokens.accessToken, tokens.refreshToken)
                            response.request.newBuilder()
                                .header("Authorization", "Bearer ${tokens.accessToken}")
                                .build()
                        }
                        refreshResponse.code() == 429 -> {
                            // Rate-limited — don't nuke stored tokens over a transient
                            // limit, just give up this retry attempt.
                            null
                        }
                        else -> {
                            // Refresh token itself is invalid/expired/already-rotated.
                            tokenStore.clear()
                            authEventBus.notifyLoggedOut()
                            null
                        }
                    }
                } catch (_: Exception) {
                    // Network failure during refresh — leave tokens intact, just
                    // fail this attempt so the caller sees the original 401.
                    null
                }
            }
        }
    }

    private fun responseCount(response: Response): Int {
        var result = 1
        var prior = response.priorResponse
        while (prior != null) {
            result++
            prior = prior.priorResponse
        }
        return result
    }
}
