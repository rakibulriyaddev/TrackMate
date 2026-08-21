package com.trackmate.app.ui.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.trackmate.app.data.repository.AppUpdateDownloadRepository
import com.trackmate.app.data.repository.AppUpdateRepository
import com.trackmate.app.data.repository.DownloadStatus
import com.trackmate.app.data.repository.InstallResult
import com.trackmate.app.data.repository.UpdateDownloadState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Drives the update overlay's download/install flow. Mirrors the Dart client's
 * `downloadAndInstallUpdate()` (update_downloader.dart) — same guard against re-entrant downloads,
 * same attempts counter, same error catch-all.
 */
@HiltViewModel
class UpdateViewModel @Inject constructor(
    private val appUpdateStateHolder: AppUpdateStateHolder,
    private val appUpdateRepository: AppUpdateRepository,
    private val downloadRepository: AppUpdateDownloadRepository,
) : ViewModel() {

    val severity: StateFlow<com.trackmate.app.core.util.UpdateSeverity?> = appUpdateStateHolder.severity
    val downloadState: StateFlow<UpdateDownloadState> = appUpdateStateHolder.downloadState

    fun downloadAndInstall() {
        val current = downloadState.value
        if (current.status == DownloadStatus.DOWNLOADING) return

        val latestVersion = appUpdateStateHolder.latestVersion
        if (latestVersion == null) {
            appUpdateStateHolder.setDownloadState(
                current.copy(status = DownloadStatus.ERROR, attempts = current.attempts + 1),
            )
            return
        }

        val priorAttempts = current.attempts
        appUpdateStateHolder.setDownloadState(
            UpdateDownloadState(status = DownloadStatus.DOWNLOADING, attempts = priorAttempts),
        )

        viewModelScope.launch {
            try {
                val url = appUpdateRepository.downloadUrlFor(latestVersion)
                val file = downloadRepository.download(url) { progress ->
                    appUpdateStateHolder.setDownloadState(
                        UpdateDownloadState(
                            status = DownloadStatus.DOWNLOADING,
                            progress = progress,
                            attempts = priorAttempts,
                        ),
                    )
                }
                appUpdateStateHolder.setDownloadState(
                    UpdateDownloadState(status = DownloadStatus.INSTALLING, progress = 1f, attempts = priorAttempts),
                )

                when (downloadRepository.requestInstall(file)) {
                    InstallResult.Started -> {
                        appUpdateStateHolder.setDownloadState(
                            UpdateDownloadState(status = DownloadStatus.DONE, progress = 1f, attempts = priorAttempts),
                        )
                    }
                    InstallResult.PermissionRequired -> {
                        // Not in the Dart flow (see AppUpdateDownloadRepository) — redirect to the
                        // OS settings screen, then fall into the same error/retry state as any
                        // other failed handoff so the user can retry once granted.
                        downloadRepository.openUnknownSourcesSettings()
                        throw IllegalStateException("Install permission required")
                    }
                    InstallResult.NoHandler -> {
                        if (!downloadRepository.openPlayStore()) {
                            throw IllegalStateException("No package installer available")
                        }
                        throw IllegalStateException("Redirected to Play Store")
                    }
                }
            } catch (_: Exception) {
                appUpdateStateHolder.setDownloadState(
                    UpdateDownloadState(status = DownloadStatus.ERROR, attempts = priorAttempts + 1),
                )
            }
        }
    }
}
