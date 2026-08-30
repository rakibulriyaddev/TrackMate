package com.trackmate.app.ui.location

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel

/**
 * Root-level, no-visible-UI sibling of [com.trackmate.app.ui.update.UpdateOverlay] /
 * [com.trackmate.app.ui.GlobalErrorSnackbarHost] in [com.trackmate.app.MainActivity] — mounted
 * once so it's available regardless of the current screen. Unlike those two, this renders
 * nothing itself: the "Turn on device location?" dialog is Play Services' own system window
 * ([LocationResolutionViewModel] is the one that decides when to ask for it); this Composable is
 * purely the Activity-bound plumbing needed to launch it, since
 * `ActivityResultContracts.StartIntentSenderForResult` requires a Compose host.
 */
@Composable
fun LocationResolutionPrompt(viewModel: LocationResolutionViewModel = hiltViewModel()) {
    val resolutionRequest by viewModel.resolutionRequest.collectAsState()

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { /* Result ignored — the next PROVIDERS_CHANGED broadcast reflects whatever the user chose. */ }

    LaunchedEffect(resolutionRequest) {
        val request = resolutionRequest ?: return@LaunchedEffect
        try {
            launcher.launch(request)
        } catch (e: Exception) {
            // Best-effort — launching from a not-fully-resumed Activity can throw; mirrors
            // ChatHubClient.ackDelivered's non-critical catch/log convention.
        }
        viewModel.onResolutionPresented()
    }
}
