package com.trackmate.app.ui.splash

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.hilt.navigation.compose.hiltViewModel

/**
 * Mirrors the Dart client's `SplashScreen` (splash_screen.dart): a full-screen blocking gate
 * that requests the native location permission/service prompts (via [SplashViewModel]'s location
 * gate) before ever handing off to Login/Home. The permission-request flow itself has to live
 * here rather than in the ViewModel since `ActivityResultContracts` launchers require a Compose
 * host; the ViewModel just exposes [SplashViewModel.waitingForLocation] and re-derives
 * availability via [SplashViewModel.onLocationPermissionResult] after each result, same split as
 * `home/HomeScreen.kt` used before this permission flow moved here to match Dart's actual
 * sequencing (splash-blocking, not Home-non-blocking).
 */
@Composable
fun SplashScreen(
    viewModel: SplashViewModel = hiltViewModel(),
) {
    val waitingForLocation by viewModel.waitingForLocation.collectAsState()
    val context = LocalContext.current

    var showSettingsExplainer by remember { mutableStateOf(false) }

    val locationSettingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { viewModel.onLocationPermissionResult() }

    val appSettingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { viewModel.onLocationPermissionResult() }

    // Two-step location permission request — mirrors the Dart client's `attemptEnableLocation`
    // (location_status_service.dart): foreground (fine/coarse) first, then — only once that's
    // granted, and only on API 29+ where it's a separate grant — background location.
    val backgroundPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted && !ActivityCompat.shouldShowRequestPermissionRationale(
                context as android.app.Activity,
                Manifest.permission.ACCESS_BACKGROUND_LOCATION,
            )
        ) {
            // "Allow all the time" declined without a further rationale prompt available —
            // Android only shows that inline dialog once, so mirror Dart's deniedForever path:
            // explain, then hand off to Settings.
            showSettingsExplainer = true
        }
        viewModel.onLocationPermissionResult()
    }

    val foregroundPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        val foregroundGranted = results.values.any { it }
        if (foregroundGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            backgroundPermissionLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        } else if (!foregroundGranted) {
            showSettingsExplainer = true
            viewModel.onLocationPermissionResult()
        } else {
            viewModel.onLocationPermissionResult()
        }
    }

    // Fires once each time the gate opens (mirrors Dart's `attemptEnableLocation(context)` call
    // at the top of `_waitForLocationReady`), then relies on the launcher callbacks above +
    // `onLocationPermissionResult` to unblock `SplashViewModel`'s `available.first { it }` await.
    LaunchedEffect(waitingForLocation) {
        if (waitingForLocation) {
            foregroundPermissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
            )
        }
    }

    if (showSettingsExplainer) {
        AlertDialog(
            onDismissRequest = { /* not dismissible — Settings is the only way forward here */ },
            title = { Text("Allow location all the time") },
            text = {
                Text(
                    "TrackMate shares your location with the group even when the app is " +
                        "closed. On the next screen, set Location permission to " +
                        "\"Allow all the time\".",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showSettingsExplainer = false
                    val intent = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null),
                    )
                    appSettingsLauncher.launch(intent)
                }) {
                    Text("Open Settings")
                }
            },
        )
    }

    Surface(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator()
                if (waitingForLocation) {
                    Text(
                        text = "Allow location \"all the time\" to continue",
                        modifier = Modifier.padding(top = 12.dp),
                    )
                    TextButton(onClick = {
                        val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                        locationSettingsLauncher.launch(intent)
                    }) {
                        Text("Location settings")
                    }
                }
            }
        }
    }
}
