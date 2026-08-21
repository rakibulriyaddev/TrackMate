package com.trackmate.app.service

import android.app.PendingIntent
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.trackmate.app.MainActivity
import com.trackmate.app.R
import com.trackmate.app.data.repository.DeviceTokenRepository
import com.trackmate.app.ui.ActiveConversationTracker
import com.trackmate.app.ui.auth.AuthStateHolder
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Mirrors the Dart client's `PushNotificationService` foreground-message handling +
 * `firebaseMessagingBackgroundHandler`. There's no background-handler equivalent to port here —
 * Android shows the system notification on its own from the FCM `notification` payload while the
 * app is backgrounded/terminated (same as the Dart comment explains); [onMessageReceived] below
 * only ever runs while the app is in the foreground, same condition as the Dart `onMessage`
 * listener.
 */
@AndroidEntryPoint
class TrackMateFcmService : FirebaseMessagingService() {

    @Inject lateinit var deviceTokenRepository: DeviceTokenRepository
    @Inject lateinit var authStateHolder: AuthStateHolder
    @Inject lateinit var activeConversationTracker: ActiveConversationTracker

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    companion object {
        private const val CHANNEL_ID = "chat_messages"
        const val EXTRA_OPEN_HOME_AND_CLEAR = "open_home_and_clear_tray"
    }

    /**
     * If the user is signed in, registers the rotated token right away. If not, this is a no-op —
     * matches the Dart client, which has no "cache token before login" path either: it only ever
     * pulls+registers the *current* token reactively once `authStateProvider` reports a signed-in
     * user (see `pushRegistrationProvider`), so a token that changes while signed out is simply
     * picked up by that same pull the next time the user signs in.
     */
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        if (authStateHolder.user.value != null) {
            scope.launch { deviceTokenRepository.register(token) }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)

        val data = message.data
        val conversationId = data["conversationId"].orEmpty()
        if (conversationId.isEmpty()) return

        // Already viewing this exact conversation — the live SignalR message-append flow already
        // surfaces it, a banner here would just be a redundant echo.
        if (activeConversationTracker.current.value == conversationId) return

        val title = data["title"] ?: message.notification?.title ?: "New message"
        val body = data["body"] ?: message.notification?.body ?: ""

        showLocalNotification(conversationId, title, body)
    }

    private fun showLocalNotification(conversationId: String, title: String, body: String) {
        // Stable per-conversation id/tag — a second message from the same chat updates this same
        // system notification instead of stacking a new one, mirroring the backend's Android
        // collapseKey/tag.
        val notificationId = conversationId.hashCode() and 0x7fffffff

        val tapIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_HOME_AND_CLEAR, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            notificationId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(this).apply {
            // POST_NOTIFICATIONS may not be granted on Android 13+ — matches the Dart client's own
            // "best effort" stance (see push_notification_service.dart's requestPermission comment):
            // a denied permission just means no local notification shows, nothing else breaks.
            if (androidx.core.content.ContextCompat.checkSelfPermission(
                    this@TrackMateFcmService,
                    android.Manifest.permission.POST_NOTIFICATIONS,
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                notify(conversationId, notificationId, notification)
            }
        }
    }
}
