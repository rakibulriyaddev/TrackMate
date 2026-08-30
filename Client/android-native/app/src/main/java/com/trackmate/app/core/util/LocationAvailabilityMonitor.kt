package com.trackmate.app.core.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Native equivalent of the Dart client's `locationAvailableNotifier`/`LocationStatusMonitor`
 * (location_status_service.dart): true only when the device's location service is on AND the
 * app holds background location permission — `LocationPermission.always` on the Dart side has
 * no single Android equivalent, so it's modeled here as fine-or-coarse *and* (on API 29+)
 * `ACCESS_BACKGROUND_LOCATION`, since that's the actual permission the foreground service needs
 * to keep uploading while the app is minimized or closed.
 *
 * Kept live via a `PROVIDERS_CHANGED` broadcast receiver (mirrors
 * `Geolocator.getServiceStatusStream`) plus an explicit [recheck] callable after any permission
 * flow, since permission grants/revokes have no equivalent OS broadcast.
 */
@Singleton
class LocationAvailabilityMonitor @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val _available = MutableStateFlow(false)
    val available: StateFlow<Boolean> = _available.asStateFlow()

    /** Just the OS toggle, not folded with permission state like [available] — a Play Services
     * resolution dialog can fix "service is off" but not "permission revoked", so callers that
     * want to react to the former specifically (see [com.trackmate.app.ui.location
     * .LocationResolutionViewModel]) need this narrower signal. */
    private val _serviceEnabled = MutableStateFlow(false)
    val serviceEnabled: StateFlow<Boolean> = _serviceEnabled.asStateFlow()

    private var receiverRegistered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            recheck()
        }
    }

    /** Idempotent — safe to call more than once, only the first call registers the receiver. */
    fun start() {
        recheck()
        if (receiverRegistered) return
        receiverRegistered = true
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(LocationManager.PROVIDERS_CHANGED_ACTION),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    /** Re-derives availability from current OS state — call after any permission request result. */
    fun recheck() {
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        val serviceEnabled = locationManager?.isLocationEnabled == true

        val fineOrCoarseGranted =
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_COARSE_LOCATION) ==
                    PackageManager.PERMISSION_GRANTED

        val backgroundGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_BACKGROUND_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        _serviceEnabled.value = serviceEnabled
        _available.value = serviceEnabled && fineOrCoarseGranted && backgroundGranted
    }
}
