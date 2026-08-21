package com.trackmate.app.data.realtime

import com.google.firebase.messaging.FirebaseMessaging
import com.trackmate.app.data.repository.DeviceTokenRepository
import com.trackmate.app.ui.auth.AuthStateHolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Watches [AuthStateHolder] and registers/unregisters the FCM device token accordingly — the
 * native equivalent of the Dart client's `pushRegistrationProvider` (register) combined with
 * `PushNotificationService.unregisterForUser` (unregister on logout), wired app-wide the same
 * way [ChatHubLifecycleManager] is (a single always-alive collector started once from
 * `TrackMateApp.onCreate`, not tied to any one screen's lifecycle).
 */
@Singleton
class PushTokenLifecycleManager @Inject constructor(
    private val authStateHolder: AuthStateHolder,
    private val deviceTokenRepository: DeviceTokenRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var started = false
    private var signedIn = false

    /** Idempotent — safe to call more than once, only the first call does anything. */
    fun start() {
        if (started) return
        started = true
        authStateHolder.user
            .onEach { user ->
                if (user != null) {
                    signedIn = true
                    registerCurrentToken()
                } else if (signedIn) {
                    signedIn = false
                    unregisterCurrentToken()
                }
            }
            .launchIn(scope)
    }

    private suspend fun registerCurrentToken() {
        try {
            val token = FirebaseMessaging.getInstance().token.await()
            deviceTokenRepository.register(token)
        } catch (_: Exception) {
            // Best-effort — a missed registration just means no push until the next successful
            // sync (app relaunch, token rotation via TrackMateFcmService.onNewToken, next login).
        }
    }

    private suspend fun unregisterCurrentToken() {
        try {
            val token = FirebaseMessaging.getInstance().token.await()
            deviceTokenRepository.unregister(token)
        } catch (_: Exception) {
            // ignore — logging out must never get stuck on a network call.
        }
        try {
            FirebaseMessaging.getInstance().deleteToken()
        } catch (_: Exception) {
            // ignore
        }
    }
}
