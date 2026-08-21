package com.trackmate.app.data.repository

import com.trackmate.app.core.util.UpdateSeverity
import com.trackmate.app.core.util.VersionCompare
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Mirrors the Dart client's `compareVersions` call site + `ApiConstants.apkDownloadUrlForVersion`
 * (update_checker.dart / api_constants.dart). Makes no network call of its own — the
 * backend-reported "latest" version comes from the same `/api/app/authenticate` round trip
 * [AppRepository.authenticateOnStartup] already makes on splash (see `AppAuthenticateResponseDto
 * .version`), exactly as the Dart client folds the version check into its startup auth call
 * rather than polling a separate endpoint.
 */
@Singleton
class AppUpdateRepository @Inject constructor() {

    fun checkForUpdate(currentVersion: String, latestVersion: String): UpdateSeverity =
        VersionCompare.compare(currentVersion, latestVersion)

    /**
     * Direct APK download, served statically by nginx (not through Play Store). Filenames are
     * per-version (`trackmate-X.Y.Z.apk`) — nginx keeps the last 3 releases, so the URL must be
     * built from the version the backend just reported rather than a fixed name. This base URL
     * is intentionally hardcoded (not [com.trackmate.app.BuildConfig.API_BASE_URL]) — mirrors
     * `ApiConstants.apkDownloadBaseUrl`, which is likewise a fixed prod URL regardless of the
     * dev/local API override, since APK downloads are only relevant for release builds.
     */
    fun downloadUrlFor(version: String): String = "$APK_DOWNLOAD_BASE_URL/trackmate-$version.apk"

    companion object {
        private const val APK_DOWNLOAD_BASE_URL = "https://trackmate.ttzs.live/downloads"
    }
}
