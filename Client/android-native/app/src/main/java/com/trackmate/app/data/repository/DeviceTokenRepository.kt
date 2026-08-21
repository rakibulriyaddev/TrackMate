package com.trackmate.app.data.repository

import com.trackmate.app.data.remote.DeviceTokenApi
import com.trackmate.app.data.remote.dto.DeviceTokenRequest
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Wraps [DeviceTokenApi]. Both calls are best-effort — a missed
 * register/unregister just means no push until the next successful sync
 * (app relaunch, token rotation, next login), mirroring the Dart client's
 * `PushNotificationService._syncToken`/`unregisterForUser`, which swallow
 * every exception for this non-critical feature.
 */
@Singleton
class DeviceTokenRepository @Inject constructor(
    private val deviceTokenApi: DeviceTokenApi,
) {
    suspend fun register(token: String) {
        if (token.isBlank()) return
        try {
            deviceTokenApi.register(DeviceTokenRequest(token))
        } catch (_: Exception) {
            // ignore — best-effort, see class doc.
        }
    }

    suspend fun unregister(token: String) {
        if (token.isBlank()) return
        try {
            deviceTokenApi.unregister(DeviceTokenRequest(token))
        } catch (_: Exception) {
            // ignore — logging out must never get stuck on a network call.
        }
    }
}
