package com.trackmate.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.preference.PreferenceManager
import com.trackmate.app.data.realtime.ChatHubLifecycleManager
import com.trackmate.app.data.realtime.LocationLifecycleManager
import com.trackmate.app.data.realtime.PushTokenLifecycleManager
import dagger.hilt.android.HiltAndroidApp
import org.osmdroid.config.Configuration
import javax.inject.Inject

@HiltAndroidApp
class TrackMateApp : Application() {

    @Inject
    lateinit var chatHubLifecycleManager: ChatHubLifecycleManager

    @Inject
    lateinit var pushTokenLifecycleManager: PushTokenLifecycleManager

    @Inject
    lateinit var locationLifecycleManager: LocationLifecycleManager

    override fun onCreate() {
        super.onCreate()

        // Must exist before any FCM message arrives, foreground or backgrounded: the manifest's
        // com.google.firebase.messaging.default_notification_channel_id meta-data names this
        // channel for the OS's own auto-display path (background/killed app), and
        // TrackMateFcmService.showLocalNotification names it for the foreground path — if it was
        // never created, Android silently falls back to "fcm_fallback_notification_channel"
        // instead, which is what was actually observed on-device.
        createNotificationChannel()

        // App-wide: connects/disconnects the SignalR hub as sign-in state changes, independent
        // of which screen (if any) is currently visible. See ChatHubLifecycleManager's doc.
        chatHubLifecycleManager.start()

        // App-wide: registers/unregisters the FCM device token as sign-in state changes. See
        // PushTokenLifecycleManager's doc.
        pushTokenLifecycleManager.start()

        // App-wide: starts/stops the location foreground service as sign-in state and
        // location-permission/service availability change. See LocationLifecycleManager's doc.
        locationLifecycleManager.start()

        // osmdroid requires a one-time global config + explicit user-agent before any MapView
        // is created, or CartoDB's tile server starts throttling/blocking requests — done once
        // here rather than per-MapView (Phase 6, Map tab).
        Configuration.getInstance().load(
            this,
            PreferenceManager.getDefaultSharedPreferences(this),
        )
        Configuration.getInstance().userAgentValue = packageName
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            "chat_messages",
            "Chat messages",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "New messages in your conversations"
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }
}
