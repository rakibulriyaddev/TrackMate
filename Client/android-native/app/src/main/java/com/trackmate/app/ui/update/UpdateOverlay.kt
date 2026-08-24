package com.trackmate.app.ui.update

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.trackmate.app.core.util.UpdateSeverity
import com.trackmate.app.data.repository.AppUpdateDownloadRepository
import com.trackmate.app.data.repository.DownloadStatus
import kotlin.math.roundToInt

/**
 * Root-level overlay — rendered as a Compose sibling of the NavHost in [com.trackmate.app
 * .MainActivity], not as a pushed/navigated screen — so it survives the Splash -> Login/Home
 * transition and stays on top regardless of the current route. Mirrors the Dart client's
 * `UpdateOverlay` (update_dialog.dart), including its rationale: a screen-level dialog would get
 * dismissed by navigation before the user ever saw it, so this renders unconditionally on top
 * instead.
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

    if (severity == null || severity == UpdateSeverity.NONE) return

    val exhausted = download.status == DownloadStatus.ERROR &&
        download.attempts >= AppUpdateDownloadRepository.MAX_DOWNLOAD_RETRIES

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.54f)),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.padding(horizontal = 40.dp, vertical = 24.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Column(modifier = Modifier.padding(24.dp).fillMaxWidth()) {
                when (download.status) {
                    DownloadStatus.DOWNLOADING -> {
                        Text("Updating", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(20.dp))
                        LinearProgressIndicator(
                            progress = { if (download.progress > 0f) download.progress else 0f },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "${(download.progress * 100).roundToInt()}%",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }

                    DownloadStatus.INSTALLING -> {
                        Text("Installing", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(20.dp))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    DownloadStatus.DONE -> {
                        Text("Installing", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(20.dp))
                        LinearProgressIndicator(progress = { 1f }, modifier = Modifier.fillMaxWidth())
                    }

                    DownloadStatus.IDLE, DownloadStatus.ERROR -> {
                        Text("Update available", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(16.dp))
                        Text("A required update is available. Please update TrackMate to continue.")
                        if (download.status == DownloadStatus.ERROR) {
                            Spacer(Modifier.height(12.dp))
                            Text(
                                if (exhausted) {
                                    "Download failed after " +
                                        "${AppUpdateDownloadRepository.MAX_DOWNLOAD_RETRIES} attempts. " +
                                        "Please check your connection and restart the app."
                                } else {
                                    "Download failed. Please try again."
                                },
                                color = Color(0xFFF44336),
                                fontSize = 13.sp,
                            )
                        }
                        Spacer(Modifier.height(24.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            if (!exhausted) {
                                TextButton(onClick = { viewModel.downloadAndInstall() }) {
                                    Text(if (download.status == DownloadStatus.ERROR) "Retry" else "Update")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
