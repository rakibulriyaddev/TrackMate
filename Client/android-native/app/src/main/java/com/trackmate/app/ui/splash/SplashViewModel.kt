package com.trackmate.app.ui.splash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.trackmate.app.BuildConfig
import com.trackmate.app.core.storage.TokenStore
import com.trackmate.app.core.util.LocationAvailabilityMonitor
import com.trackmate.app.core.util.UpdateSeverity
import com.trackmate.app.data.repository.AppRepository
import com.trackmate.app.data.repository.AppUpdateRepository
import com.trackmate.app.ui.auth.AuthStateHolder
import com.trackmate.app.ui.update.AppUpdateStateHolder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface SplashRoute {
    data object Loading : SplashRoute
    data object Login : SplashRoute
    data object Home : SplashRoute
}

@HiltViewModel
class SplashViewModel @Inject constructor(
    private val appRepository: AppRepository,
    private val appUpdateRepository: AppUpdateRepository,
    private val appUpdateStateHolder: AppUpdateStateHolder,
    private val tokenStore: TokenStore,
    private val authStateHolder: AuthStateHolder,
    private val locationAvailabilityMonitor: LocationAvailabilityMonitor,
) : ViewModel() {

    private val _route = MutableStateFlow<SplashRoute>(SplashRoute.Loading)
    val route: StateFlow<SplashRoute> = _route.asStateFlow()

    // True while splash is parked on the location gate, waiting for the native
    // permission/service prompt to be resolved — mirrors the Dart client's
    // `_waitingForLocation` flag (splash_screen.dart), which drives the
    // "Allow location all the time" status line under the spinner.
    private val _waitingForLocation = MutableStateFlow(false)
    val waitingForLocation: StateFlow<Boolean> = _waitingForLocation.asStateFlow()

    init {
        resolve()
    }

    /**
     * Re-derives location availability after a permission/service-prompt result — mirrors the
     * Dart client's `locationStatusMonitor.recheck()` call inside `attemptEnableLocation`.
     * Called by [com.trackmate.app.ui.splash.SplashScreen] after each launcher result.
     */
    fun onLocationPermissionResult() {
        locationAvailabilityMonitor.recheck()
    }

    /**
     * Always hits `/api/app/authenticate` — even with no stored refresh token — so the
     * version-check-and-gate runs on every cold start, logged in or not. Mirrors the Dart
     * client's `SplashScreen._fetchStartupInfo`, which likewise always calls
     * `fetchStartupInfo()` (sending a possibly-null refresh token) rather than special-casing
     * the logged-out case. Previously this short-circuited straight to [SplashRoute.Login]
     * when no refresh token was stored, silently skipping the update check for logged-out users.
     */
    private fun resolve() {
        viewModelScope.launch {
            val destination = try {
                val result = appRepository.authenticateOnStartup()
                val severity = appUpdateRepository.checkForUpdate(BuildConfig.VERSION_NAME, result.version)
                appUpdateStateHolder.reportVersionCheck(severity, result.version)

                if (result.isAuthenticated) {
                    authStateHolder.refreshFromStore()
                    SplashRoute.Home
                } else {
                    tokenStore.clear()
                    SplashRoute.Login
                }
            } catch (_: Exception) {
                // Network/server failure on startup — fall back to whatever's
                // already in storage rather than stranding the user on Login
                // just because the connectivity check itself failed. No version
                // was fetched, so there's nothing to gate the update overlay on.
                if (authStateHolder.user.value != null) SplashRoute.Home else SplashRoute.Login
            }

            // Gate order: update -> location -> route, mirrors the Dart client's
            // `_waitForUpdateDialogResolved` then `_waitForLocationReady` (splash_screen.dart) —
            // splash must not hand off to Login/Home while a forced update prompt is still open.
            // Both MINOR and MAJOR are forced and never resolve on their own in this session (the
            // overlay only clears once an update is actually installed), so this suspends
            // indefinitely in that case rather than racing the route change.
            appUpdateStateHolder.severity.first { it == null || it == UpdateSeverity.NONE }

            // Location gate: blocks handing off to Login/Home until location service +
            // "Allow all the time" permission are both granted — mirrors Dart's
            // `_waitForLocationReady`. This gate applies even when routing to Login, exactly as
            // in the Dart source (the location gate runs before the auth-based route decision is
            // acted on, regardless of which route it resolved to).
            locationAvailabilityMonitor.recheck()
            if (!locationAvailabilityMonitor.available.value) {
                _waitingForLocation.value = true
                locationAvailabilityMonitor.available.first { it }
                _waitingForLocation.value = false
            }

            _route.value = destination
        }
    }
}
