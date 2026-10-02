package com.trackmate.app.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.trackmate.app.ui.theme.TrackMateTheme

/** The one snackbar look: inverse surface, rounded, brand-colored action. */
@Composable
fun TmSnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    val colors = TrackMateTheme.colors
    SnackbarHost(hostState = hostState, modifier = modifier) { data ->
        Snackbar(
            snackbarData = data,
            shape = MaterialTheme.shapes.medium,
            containerColor = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            actionColor = if (colors.isDark) colors.primaryDeep else colors.splashGlow,
        )
    }
}
