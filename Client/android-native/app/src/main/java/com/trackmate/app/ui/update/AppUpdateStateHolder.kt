package com.trackmate.app.ui.update

import com.trackmate.app.core.util.UpdateSeverity
import com.trackmate.app.data.repository.UpdateDownloadState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * App-scoped source of truth for the update prompt/progress, read by [UpdateOverlay] wherever
 * it's rendered (see [com.trackmate.app.MainActivity] — a root-level Compose sibling of the
 * NavHost, not tied to one route) and written by [SplashViewModel][com.trackmate.app.ui.splash
 * .SplashViewModel] (the version check) and [UpdateViewModel] (the download/install flow).
 * Mirrors the Dart client's `updateSeverityNotifier`/`updateLatestVersionNotifier`/
 * `updateDownloadNotifier` (update_checker.dart / update_downloader.dart), collapsed into one
 * Hilt singleton rather than three global `ValueNotifier`s — same "app-wide state that survives
 * screen changes" role as [com.trackmate.app.ui.auth.AuthStateHolder].
 */
@Singleton
class AppUpdateStateHolder @Inject constructor() {

    private val _severity = MutableStateFlow<UpdateSeverity?>(null)
    val severity: StateFlow<UpdateSeverity?> = _severity.asStateFlow()

    private val _downloadState = MutableStateFlow(UpdateDownloadState())
    val downloadState: StateFlow<UpdateDownloadState> = _downloadState.asStateFlow()

    /** The backend-reported version that triggered [severity] — needed to build the per-version
     * download URL. Mirrors `updateLatestVersionNotifier`. */
    var latestVersion: String? = null
        private set

    fun reportVersionCheck(severity: UpdateSeverity, latestVersion: String) {
        this.latestVersion = latestVersion
        _severity.value = severity
    }

    fun setDownloadState(state: UpdateDownloadState) {
        _downloadState.value = state
    }
}
