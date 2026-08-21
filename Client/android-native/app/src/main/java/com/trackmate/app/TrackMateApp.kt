package com.trackmate.app

import android.app.Application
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
}
