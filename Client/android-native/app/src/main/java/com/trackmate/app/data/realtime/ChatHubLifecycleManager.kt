package com.trackmate.app.data.realtime

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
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
 *
 * Also revives the hub on app foreground: [ChatHubClient]'s own automatic reconnect retries
 * indefinitely (see its doc) but backs off up to 60s between attempts, and while backgrounded
 * Doze can suspend that waiting coroutine outright regardless of what delay it holds — so this
 * is less "the loop gave up" and more "the loop may not get to run on schedule at all." Calling
 * [ChatHubClient.forceReconnect] on resume skips straight past whatever wait is pending instead
 * of waiting out a backoff window (or a Doze-deferred one) the user has no visibility into.
 * [ProcessLifecycleOwner] fires once for the whole app regardless of which screen is visible,
 * matching this class's existing app-wide (not per-screen) scope.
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

        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                if (authStateHolder.user.value != null) chatHubClient.forceReconnect()
            }
        })
    }
}
