package com.trackmate.app.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Mirrors `TrackMate.Domain.DTOs.DeviceTokenRequest` — body for both
 * `POST /api/device-token` and `DELETE /api/device-token`. */
@Serializable
data class DeviceTokenRequest(
    @SerialName("token") val token: String,
)
