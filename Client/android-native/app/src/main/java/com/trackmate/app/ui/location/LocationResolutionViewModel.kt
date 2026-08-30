package com.trackmate.app.ui.location

import android.content.Context
import androidx.activity.result.IntentSenderRequest
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.common.api.ResolvableApiException
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.LocationSettingsRequest
import com.google.android.gms.location.Priority
import com.trackmate.app.core.util.LocationAvailabilityMonitor
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

/**
 * Re-triggers Android's native "Turn on device location?" resolution dialog (same one Google
 * Maps shows — Play Services' [com.google.android.gms.location.SettingsClient], not a custom
 * in-app dialog) any time the OS location toggle is switched off during an already-running
 * session. Native port of the Dart client's `LocationStatusMonitor` re-trigger behavior (see
 * docs/DECISIONS.md's 2026-07-25 entry) — [com.trackmate.app.ui.splash.SplashScreen] already
 * gates the *first* handoff to Login/Home on location being available, but nothing previously
 * reacted to location being toggled off again afterward; it just silently stopped
 * [com.trackmate.app.service.LocationForegroundService] via [com.trackmate.app.data.realtime
 * .LocationLifecycleManager].
 *
 * Two guards keep this from misfiring:
 * - [hasEverBeenEnabled] latches true the first time the service is seen on, so this never fires
 *   while still parked on Splash's own location gate (which already has its own "waiting for
 *   location" UI for the same condition) — only for a session that got past it.
 * - [promptedForCurrentOutage] caps this to one attempt per continuous off-stretch, reset only
 *   when the service flips back on.
 *
 * Fires on two paths, both landing on [attemptResolution]:
 * 1. A true->false edge on [LocationAvailabilityMonitor.serviceEnabled] while foregrounded — the
 *    common case (matches the old Dart behavior literally).
 * 2. [ProcessLifecycleOwner]'s `onStart` (app foreground-resume), if service is still off — a
 *    resolution dialog cannot appear over a backgrounded app at all (Android forbids launching
 *    one from a non-resumed Activity), so a broadcast delivered while minimized would otherwise
 *    just be dropped; this is the earliest point it validly can show. Exact same idiom as
 *    [com.trackmate.app.data.realtime.ChatHubLifecycleManager]'s existing foreground-resume
 *    force-reconnect, for the same underlying reason (Doze can defer/drop things in the
 *    background regardless of what's pending).
 */
@HiltViewModel
class LocationResolutionViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val locationAvailabilityMonitor: LocationAvailabilityMonitor,
) : ViewModel() {

    private val _resolutionRequest = MutableStateFlow<IntentSenderRequest?>(null)
    val resolutionRequest: StateFlow<IntentSenderRequest?> = _resolutionRequest.asStateFlow()

    private var hasEverBeenEnabled = false
    private var promptedForCurrentOutage = false

    init {
        locationAvailabilityMonitor.serviceEnabled
            .onEach { enabled ->
                if (enabled) {
                    hasEverBeenEnabled = true
                    promptedForCurrentOutage = false
                } else if (hasEverBeenEnabled && !promptedForCurrentOutage && isAppForegrounded()) {
                    attemptResolution()
                }
            }
            .launchIn(viewModelScope)

        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                if (hasEverBeenEnabled && !promptedForCurrentOutage &&
                    !locationAvailabilityMonitor.serviceEnabled.value
                ) {
                    attemptResolution()
                }
            }
        })
    }

    private fun isAppForegrounded(): Boolean =
        ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)

    private fun attemptResolution() {
        promptedForCurrentOutage = true
        viewModelScope.launch {
            if (locationAvailabilityMonitor.serviceEnabled.value) return@launch
            try {
                val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 10_000L).build()
                val settingsRequest = LocationSettingsRequest.Builder().addLocationRequest(request).build()
                LocationServices.getSettingsClient(context).checkLocationSettings(settingsRequest).await()
            } catch (e: ResolvableApiException) {
                _resolutionRequest.value = IntentSenderRequest.Builder(e.resolution).build()
            } catch (e: Exception) {
                // Not resolvable (e.g. no Play Services on this device) — best-effort, same as
                // the rest of this app's location handling; nothing else to do.
            }
        }
    }

    /** Called after [LocationResolutionPrompt] has launched the request, so the same
     * [IntentSenderRequest] doesn't get re-launched on the next recomposition. */
    fun onResolutionPresented() {
        _resolutionRequest.value = null
    }
}
