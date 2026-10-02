package com.trackmate.app.ui.update

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import com.trackmate.app.R
import com.trackmate.app.core.util.UpdateSeverity
import com.trackmate.app.data.repository.AppUpdateDownloadRepository
import com.trackmate.app.data.repository.DownloadStatus
import com.trackmate.app.ui.components.TmIconTile
import com.trackmate.app.ui.components.TmPrimaryButton
import com.trackmate.app.ui.theme.TmSpacing
import com.trackmate.app.ui.theme.TrackMateTheme
import kotlin.math.roundToInt

/**
 * Root-level overlay — rendered as a Compose sibling of the NavHost in [com.trackmate.app
 * .MainActivity], not as a navigated screen — so it survives the Splash -> Login/Home transition
 * and stays on top regardless of the current route (a screen-level dialog would get dismissed by
 * navigation before the user ever saw it).
 *
 * Both severities are forced: the overlay blocks the screen underneath until an update is
 * actually installed. Tapping Update swaps the prompt for a progress view (Updating ->
 * Installing); there is still no way past the overlay without installing. If the download fails
 * [AppUpdateDownloadRepository.MAX_DOWNLOAD_RETRIES] times, the overlay shows the exhausted error
 * with no Retry.
 */
@Composable
fun UpdateOverlay(viewModel: UpdateViewModel = hiltViewModel()) {
    val severity by viewModel.severity.collectAsState()
    val download by viewModel.downloadState.collectAsState()
    val colors = TrackMateTheme.colors

    if (severity == null || severity == UpdateSeverity.NONE) return

    val exhausted = download.status == DownloadStatus.ERROR &&
        download.attempts >= AppUpdateDownloadRepository.MAX_DOWNLOAD_RETRIES

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.scrim)
            // Swallow touches so nothing underneath is reachable.
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.padding(horizontal = TmSpacing.xxl, vertical = TmSpacing.xl),
            shape = MaterialTheme.shapes.extraLarge,
            color = colors.surface,
            contentColor = colors.textPrimary,
        ) {
            Column(modifier = Modifier.padding(TmSpacing.xl).fillMaxWidth()) {
                TmIconTile(Icons.Outlined.SystemUpdate)
                Spacer(Modifier.height(TmSpacing.lg))
                val title = when (download.status) {
                    DownloadStatus.DOWNLOADING -> R.string.update_title_updating
                    DownloadStatus.INSTALLING, DownloadStatus.DONE -> R.string.update_title_installing
                    DownloadStatus.IDLE, DownloadStatus.ERROR -> R.string.update_title_available
                }
                Text(stringResource(title), style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(TmSpacing.md))
                when (download.status) {
                    DownloadStatus.DOWNLOADING -> {
                        Spacer(Modifier.height(TmSpacing.sm))
                        LinearProgressIndicator(
                            progress = { if (download.progress > 0f) download.progress else 0f },
                            modifier = Modifier.fillMaxWidth(),
                            color = colors.primary,
                            trackColor = colors.surface2,
                        )
                        Spacer(Modifier.height(TmSpacing.sm))
                        Text(
                            stringResource(R.string.update_progress, (download.progress * 100).roundToInt()),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }

                    DownloadStatus.INSTALLING -> {
                        Spacer(Modifier.height(TmSpacing.sm))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = colors.primary, trackColor = colors.surface2)
                    }

                    DownloadStatus.DONE -> {
                        Spacer(Modifier.height(TmSpacing.sm))
                        LinearProgressIndicator(
                            progress = { 1f },
                            modifier = Modifier.fillMaxWidth(),
                            color = colors.primary,
                            trackColor = colors.surface2,
                        )
                    }

                    DownloadStatus.IDLE, DownloadStatus.ERROR -> {
                        Text(
                            stringResource(R.string.update_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                        )
                        if (download.status == DownloadStatus.ERROR) {
                            Spacer(Modifier.height(TmSpacing.md))
                            Text(
                                if (exhausted) {
                                    pluralStringResource(
                                        R.plurals.update_failed_exhausted,
                                        AppUpdateDownloadRepository.MAX_DOWNLOAD_RETRIES,
                                        AppUpdateDownloadRepository.MAX_DOWNLOAD_RETRIES,
                                    )
                                } else {
                                    stringResource(R.string.update_failed_retry)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.danger,
                            )
                        }
                        if (!exhausted) {
                            Spacer(Modifier.height(TmSpacing.xl))
                            TmPrimaryButton(
                                text = stringResource(
                                    if (download.status == DownloadStatus.ERROR) R.string.action_retry else R.string.update_action_update,
                                ),
                                onClick = { viewModel.downloadAndInstall() },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(TmSpacing.xs))
            }
        }
    }
}
