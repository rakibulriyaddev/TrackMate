package com.trackmate.app.core.util

import java.time.Duration
import java.time.Instant
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Straight-line (haversine) distance helpers, shared by anything that shows "how far away" a
 * member/peer is — as opposed to OSRM route distance. Mirrors Dart's `GeoUtils`.
 */
object GeoUtils {

    private const val EARTH_RADIUS_METERS = 6371000.0

    fun haversineMeters(aLat: Double, aLon: Double, bLat: Double, bLon: Double): Double {
        fun toRad(deg: Double) = deg * Math.PI / 180
        val dLat = toRad(bLat - aLat)
        val dLon = toRad(bLon - aLon)
        val h = sin(dLat / 2) * sin(dLat / 2) +
            cos(toRad(aLat)) * cos(toRad(bLat)) * sin(dLon / 2) * sin(dLon / 2)
        return EARTH_RADIUS_METERS * 2 * atan2(sqrt(h), sqrt(1 - h))
    }

    fun formatDistance(meters: Double): String =
        if (meters < 1000) "${meters.roundToLong()} m" else "%.1f km".format(meters / 1000)

    /** "5 min ago" / "2 h ago" / "3 days ago" / "4 mon ago" / "1 year ago". */
    fun formatRelativeAgo(updatedAt: Instant): String {
        val diff = Duration.between(updatedAt, Instant.now())
        val minutes = diff.toMinutes()
        if (minutes < 1) return "just now"
        if (minutes < 60) return "$minutes min ago"
        val hours = diff.toHours()
        if (hours < 24) return "$hours h ago"
        val days = diff.toDays()
        if (days < 30) return "$days day${if (days == 1L) "" else "s"} ago"
        if (days < 365) {
            val months = days / 30
            return "$months mon${if (months == 1L) "" else "s"} ago"
        }
        val years = days / 365
        return "$years year${if (years == 1L) "" else "s"} ago"
    }

    /** "1.1 km away (now)" while active, "1.1 km away (5 min ago)" once stale. */
    fun formatDistanceStatus(meters: Double, isActive: Boolean, updatedAt: Instant?): String {
        val dist = formatDistance(meters)
        if (updatedAt == null) return "$dist away"
        return if (isActive) "$dist away (now)" else "$dist away (${formatRelativeAgo(updatedAt)})"
    }
}
