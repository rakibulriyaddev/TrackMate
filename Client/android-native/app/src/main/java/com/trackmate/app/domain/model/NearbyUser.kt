package com.trackmate.app.domain.model

import kotlin.math.roundToInt

/**
 * A user near the caller's current location, with straight-line distance.
 * Mirrors the Dart client's `NearbyUser` domain model 1:1.
 */
data class NearbyUser(
    val id: String,
    /** Username (used for API calls). */
    val name: String,
    val fullName: String? = null,
    val photoUrl: String? = null,
    val distanceMeters: Double = 0.0,
) {
    val displayName: String get() = fullName?.takeIf { it.isNotEmpty() } ?: name

    val avatarInitial: String
        get() = if (name.isNotEmpty()) name[0].uppercaseChar().toString() else "?"

    /** Same rounding rule as the Dart client's map_tab.dart route-distance formatter. */
    val distanceLabel: String
        get() = if (distanceMeters < 1000) {
            "${distanceMeters.roundToInt()} m"
        } else {
            "%.1f km".format(distanceMeters / 1000)
        }
}
