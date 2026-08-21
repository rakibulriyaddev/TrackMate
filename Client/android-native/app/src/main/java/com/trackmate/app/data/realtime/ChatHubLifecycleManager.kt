package com.trackmate.app.data.realtime

import com.trackmate.app.ui.auth.AuthStateHolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Watches [AuthStateHolder] and connects/disconnects [ChatHubClient] automatically — the native
 * equivalent of the Dart client's `signalRConnectionProvider`. Wired from a single always-alive
 * collector ([start], called once from `TrackMateApp.onCreate`) rather than from any particular
 * screen's ViewModel, since the hub connection should track sign-in state app-wide, not any one
 * screen's visibility.
 *
 * Doesn't need to react to token *rotation* specifically — [ChatHubClient] already re-reads the
 * access token fresh from `TokenStore` on every (re)connect attempt it makes on its own, so a
 * silent refresh (which writes straight to `TokenStore` without ever touching
 * [AuthStateHolder]'s in-memory state) is picked up naturally on the hub's own next reconnect.
 */
@Singleton
class ChatHubLifecycleManager @Inject constructor(
    private val authStateHolder: AuthStateHolder,
    private val chatHubClient: ChatHubClient,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var started = false

    /** Idempotent — safe to call more than once, only the first call does anything. */
    fun start() {
        if (started) return
        started = true
        authStateHolder.user
            .onEach { user ->
                if (user != null) chatHubClient.connect() else chatHubClient.disconnect()
            }
            .launchIn(scope)
    }
}
