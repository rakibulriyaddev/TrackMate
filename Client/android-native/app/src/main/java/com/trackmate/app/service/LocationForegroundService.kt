package com.trackmate.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.trackmate.app.R
import com.trackmate.app.data.repository.SocialRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

/**
 * Native port of the Dart client's `LocationTaskHandler` (location_task_handler.dart), run as a
 * real Android foreground service rather than a `flutter_foreground_task` background isolate.
 *
 * Intentional simplification vs the Dart source: the Dart isolate has no Riverpod container, so
 * it builds its own auth-aware Dio client from tokens read straight out of secure storage, with
 * its own copy of the refresh-token dance. Here, [SocialRepository] is injected directly via
 * Hilt and shares the same Retrofit client (and `TokenAuthenticator` 401-refresh interceptor) as
 * the rest of the app — no duplicated auth logic needed.
 */
@AndroidEntryPoint
class LocationForegroundService : Service() {

    @Inject lateinit var socialRepository: SocialRepository

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var tickJob: kotlinx.coroutines.Job? = null

    override fun onCreate() {
        super.onCreate()
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, buildNotification())

        if (tickJob == null) {
            tickJob = scope.launch {
                while (isActive) {
                    tick()
                    // Mirrors the Dart client's `ForegroundTaskEventAction.repeat(30000)` — 30s tick.
                    delay(30_000)
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        tickJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private suspend fun tick() {
        // Skip the tick entirely with no network — avoids a guaranteed failure, mirrors the
        // Dart handler's `Connectivity().checkConnectivity()` gate.
        if (!isNetworkAvailable()) return

        try {
            val location = getCurrentLocation() ?: return
            socialRepository.updateLocation(
                latitude = location.latitude,
                longitude = location.longitude,
                accuracy = location.accuracy.toDouble(),
            )
        } catch (_: Exception) {
            // Silently ignore — next tick will retry, matches the Dart handler's catch-all.
        }
    }

    private fun isNetworkAvailable(): Boolean {
        val connectivityManager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private suspend fun getCurrentLocation(): android.location.Location? {
        // Mirrors the Dart handler's `Geolocator.getCurrentPosition(accuracy: LocationAccuracy.high)`.
        val cancellationTokenSource = CancellationTokenSource()
        return fusedLocationClient
            .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cancellationTokenSource.token)
            .await()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Location sharing",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Keeps your location updated for friends and groups."
        }
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("TrackMate")
            .setContentText("Sharing your location")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

    companion object {
        private const val CHANNEL_ID = "location_tracking"
        private const val NOTIFICATION_ID = 1001

        fun start(context: Context) {
            val intent = Intent(context, LocationForegroundService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, LocationForegroundService::class.java))
        }
    }
}
