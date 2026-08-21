package com.trackmate.app.core.util

/**
 * Mirrors the Dart client's `UpdateSeverity` (update_checker.dart) — three levels, not a plain
 * boolean "update available".
 */
enum class UpdateSeverity { NONE, MINOR, MAJOR }

/**
 * Mirrors the Dart client's `compareVersions`/`_majorMinor` (update_checker.dart) — compares the
 * app version against the backend-reported version at major.minor granularity only; patch/build
 * bumps never trigger an update.
 */
object VersionCompare {

    fun compare(currentVersion: String, latestVersion: String): UpdateSeverity {
        val (currentMajor, currentMinor) = majorMinor(currentVersion)
        val (latestMajor, latestMinor) = majorMinor(latestVersion)

        return when {
            latestMajor > currentMajor -> UpdateSeverity.MAJOR
            latestMajor == currentMajor && latestMinor > currentMinor -> UpdateSeverity.MINOR
            else -> UpdateSeverity.NONE
        }
    }

    private fun majorMinor(version: String): Pair<Int, Int> {
        val parts = version.split(".")
        val major = parts.getOrNull(0)?.toIntOrNull() ?: 0
        val minor = parts.getOrNull(1)?.toIntOrNull() ?: 0
        return major to minor
    }
}
