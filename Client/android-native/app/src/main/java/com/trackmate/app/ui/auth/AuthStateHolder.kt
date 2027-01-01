package com.trackmate.app.ui.auth

import com.trackmate.app.core.audio.VoiceFileStore
import com.trackmate.app.core.network.AuthEventBus
import com.trackmate.app.core.storage.TokenStore
import com.trackmate.app.data.repository.AuthRepository
import com.trackmate.app.domain.model.AuthUser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * App-scoped source of truth for "who's signed in", derived from [TokenStore].
 * Mirrors the Dart client's `authStateProvider`. Updated explicitly on
 * sign-in/logout, and cleared reactively when [AuthEventBus] reports a
 * forced logout (e.g. `TokenAuthenticator` giving up on refresh).
 */
@Singleton
class AuthStateHolder @Inject constructor(
    private val tokenStore: TokenStore,
    private val authRepository: AuthRepository,
    private val voiceFileStore: VoiceFileStore,
    authEventBus: AuthEventBus,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _user = MutableStateFlow<AuthUser?>(authRepository.getStoredUser())
    val user: StateFlow<AuthUser?> = _user.asStateFlow()

    init {
        authEventBus.loggedOut
            .onEach {
                _user.value = null
                voiceFileStore.clearCache()
            }
            .launchIn(scope)
    }

    fun setSignedIn(user: AuthUser) {
        _user.value = user
    }

    fun refreshFromStore() {
        _user.value = authRepository.getStoredUser()
    }

    fun signOut() {
        scope.launch {
            authRepository.logout()
            _user.value = null
            voiceFileStore.clearCache()
        }
    }
}
