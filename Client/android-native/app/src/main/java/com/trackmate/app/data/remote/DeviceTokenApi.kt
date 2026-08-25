package com.trackmate.app.data.remote

import com.trackmate.app.core.network.SilentError
import com.trackmate.app.data.remote.dto.DeviceTokenRequest
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.POST

/**
 * Retrofit interface for `DeviceTokenController` — bound to the
 * [com.trackmate.app.core.network.MainClient] Retrofit instance (both endpoints are
 * `[Authorize]`), mirroring the Dart client's `PushNotificationService` calling
 * `/api/device-token` off the shared authenticated `Dio`.
 */
interface DeviceTokenApi {

    @SilentError
    @POST("api/device-token")
    suspend fun register(@Body request: DeviceTokenRequest)

    @SilentError
    @DELETE("api/device-token")
    suspend fun unregister(@Body request: DeviceTokenRequest)
}
