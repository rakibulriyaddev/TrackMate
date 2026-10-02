package com.trackmate.app.ui.splash

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.app.ActivityCompat
import com.trackmate.app.R
import com.trackmate.app.ui.components.TmTextButton
import com.trackmate.app.ui.theme.TrackMateTheme

/**
 * Splash's blocking location-permission flow. Each time [waitingForLocation] turns true it
 * requests foreground (fine/coarse) location, then — once granted, on API 29+ — background
 * location. A denial without a further system prompt shows a non-dismissible explainer that hands
 * off to app Settings. Every result calls [onResult] so the ViewModel re-derives availability.
 *
 * Returns a callback that opens the system Location settings (for the "location is off" case).
 */
@Composable
internal fun rememberLocationPermissionGate(
    waitingForLocation: Boolean,
    onResult: () -> Unit,
): () -> Unit {
    val context = LocalContext.current
    var showSettingsExplainer by remember { mutableStateOf(false) }

    val locationSettingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { onResult() }

    val appSettingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { onResult() }

    val backgroundPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted && !ActivityCompat.shouldShowRequestPermissionRationale(
                context as Activity,
                Manifest.permission.ACCESS_BACKGROUND_LOCATION,
            )
        ) {
            // "Allow all the time" declined and Android won't show its inline prompt again —
            // explain, then hand off to Settings.
            showSettingsExplainer = true
        }
        onResult()
    }

    val foregroundPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        val foregroundGranted = results.values.any { it }
        if (foregroundGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            backgroundPermissionLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        } else {
            if (!foregroundGranted) showSettingsExplainer = true
            onResult()
        }
    }

    LaunchedEffect(waitingForLocation) {
        if (waitingForLocation) {
            foregroundPermissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
            )
        }
    }

    if (showSettingsExplainer) {
        val colors = TrackMateTheme.colors
        AlertDialog(
            onDismissRequest = { /* not dismissible — Settings is the only way forward here */ },
            containerColor = colors.surface,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            shape = MaterialTheme.shapes.extraLarge,
            title = { Text(stringResource(R.string.splash_bg_location_title), style = MaterialTheme.typography.titleLarge) },
            text = { Text(stringResource(R.string.splash_bg_location_body), style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TmTextButton(
                    text = stringResource(R.string.splash_open_settings),
                    onClick = {
                        showSettingsExplainer = false
                        appSettingsLauncher.launch(
                            Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null),
                            ),
                        )
                    },
                )
            },
        )
    }

    return { locationSettingsLauncher.launch(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }
}
