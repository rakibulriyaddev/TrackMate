package com.trackmate.app.data.realtime

import android.content.Context
import com.trackmate.app.core.util.LocationAvailabilityMonitor
import com.trackmate.app.service.LocationForegroundService
import com.trackmate.app.ui.auth.AuthStateHolder
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Starts/stops [LocationForegroundService] — the native equivalent of the Dart client's
 * `LocationUploadService._syncServiceState` (location_upload_service.dart): the service runs
 * only while `wantsRunning && locationAvailable`.
 *
 * Matches the Dart source's actual behavior exactly (re-checked closely — this is intentional
 * parity, not a guess): `wantsRunning` there is set the moment `HomeScreen.initState` calls
 * `.start()` on a non-autoDispose provider, and nothing in the Dart source ever calls `.stop()`
 * on logout — the service keeps running for the rest of the process even after sign-out, with
 * its periodic upload tick simply failing auth silently (no token) rather than stopping. `started`
 * below is that same one-way latch: it flips true the first time a user is observed signed in and
 * never flips back on logout, so once the upload service has started it keeps running (subject
 * only to location availability) for the rest of the process — intentionally reproducing the
 * Dart client's likely-unintentional-but-real "never stops" behavior rather than the more
 * "correct" stop-on-logout this previously did.
 */
@Singleton
class LocationLifecycleManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val authStateHolder: AuthStateHolder,
    private val locationAvailabilityMonitor: LocationAvailabilityMonitor,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var started = false

    /** Idempotent — safe to call more than once, only the first call does anything. */
    fun start() {
        if (started) return
        started = true

        locationAvailabilityMonitor.start()

        // One-way latch: true forever once any sign-in is observed, mirroring the Dart
        // provider's `_wantsRunning` which is likewise never reset back to false on logout.
        val wantsRunning = MutableStateFlow(false)
        authStateHolder.user
            .onEach { if (it != null) wantsRunning.value = true }
            .launchIn(scope)

        combine(wantsRunning, locationAvailabilityMonitor.available) { wants, available ->
            wants && available
        }
            .distinctUntilChanged()
            .onEach { shouldRun ->
                if (shouldRun) {
                    LocationForegroundService.start(context)
                } else {
                    LocationForegroundService.stop(context)
                }
            }
            .launchIn(scope)
    }
}
