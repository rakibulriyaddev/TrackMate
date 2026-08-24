package com.trackmate.app.data.realtime

import android.content.Context
import com.trackmate.app.core.util.LocationAvailabilityMonitor
import com.trackmate.app.service.LocationForegroundService
import com.trackmate.app.ui.auth.AuthStateHolder
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Starts/stops [LocationForegroundService] — the native equivalent of the Dart client's
 * `LocationUploadService._syncServiceState` (location_upload_service.dart): the service runs
 * only while `wantsRunning && locationAvailable`.
 *
 * Mirrors the Dart source's actual behavior: `AuthNotifier.logout()` (auth_provider.dart)
 * explicitly calls `locationUploadServiceProvider.stop()` right after clearing the session, so
 * the upload service stops polling GPS/uploading with a stale token on logout rather than
 * silently failing auth forever. `wantsRunning` below tracks [authStateHolder]'s current
 * sign-in state directly (not a one-way latch), so it starts on sign-in and stops again on
 * sign-out, matching that `stop()` call.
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

        combine(
            authStateHolder.user.map { it != null },
            locationAvailabilityMonitor.available,
        ) { signedIn, available -> signedIn && available }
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
