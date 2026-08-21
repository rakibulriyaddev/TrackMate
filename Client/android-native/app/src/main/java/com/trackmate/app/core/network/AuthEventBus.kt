package com.trackmate.app.core.network

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * App-scoped signal for "the user got logged out from somewhere other than an
 * explicit user action" — currently only `TokenAuthenticator` on unrecoverable
 * refresh failure. `AuthStateHolder` collects this to clear its state; any
 * other ViewModel that cares can collect it too.
 */
@Singleton
class AuthEventBus @Inject constructor() {
    private val _loggedOut = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val loggedOut: SharedFlow<Unit> = _loggedOut.asSharedFlow()

    suspend fun notifyLoggedOut() {
        _loggedOut.emit(Unit)
    }
}
