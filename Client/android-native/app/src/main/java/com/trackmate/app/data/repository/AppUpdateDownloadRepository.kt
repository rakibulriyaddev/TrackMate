package com.trackmate.app.data.repository

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

enum class DownloadStatus { IDLE, DOWNLOADING, INSTALLING, DONE, ERROR }

data class UpdateDownloadState(
    val status: DownloadStatus = DownloadStatus.IDLE,
    val progress: Float = 0f,
    val attempts: Int = 0,
)

/** Outcome of handing the downloaded APK off to the system installer. */
sealed interface InstallResult {
    /** The system installer UI was launched successfully. */
    data object Started : InstallResult

    /** [Context.getPackageManager]'s `canRequestPackageInstalls()` is false — the "Install
     * unknown apps" permission for this app hasn't been granted. */
    data object PermissionRequired : InstallResult

    /** No activity on the device can handle the install intent at all. */
    data object NoHandler : InstallResult
}

/**
 * Plain OkHttp download (no auth needed — the APK download URL is public) + system-installer
 * handoff. Mirrors the Dart client's `update_downloader.dart`, split into its own class per this
 * codebase's data/repository convention.
 */
@Singleton
class AppUpdateDownloadRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    /**
     * Streams the APK to app-private cache storage — mirrors the Dart client's use of
     * `path_provider`'s `getTemporaryDirectory()` (Android maps that to [Context.getCacheDir]),
     * not the durable app-documents directory, since the file is disposable once installed.
     */
    suspend fun download(url: String, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(url).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Download failed: HTTP ${response.code}")
            }
            val body = response.body ?: throw IOException("Empty response body")
            val total = body.contentLength()
            val file = File(context.cacheDir, "trackmate-update.apk")
            body.byteStream().use { input ->
                file.outputStream().use { output ->
                    val buffer = ByteArray(8 * 1024)
                    var totalRead = 0L
                    while (true) {
                        val bytesRead = input.read(buffer)
                        if (bytesRead == -1) break
                        output.write(buffer, 0, bytesRead)
                        totalRead += bytesRead
                        if (total > 0) onProgress(totalRead.toFloat() / total)
                    }
                }
            }
            file
        }
    }

    /**
     * Hands off to the system package installer via a `FileProvider` `content://` URI — the one
     * point where Android requires leaving the app (no in-app APK install API). Mirrors the Dart
     * client's `OpenFilex.open()` call, including its result check: OpenFilex fails *silently*
     * (no thrown exception) when there's no install-unknown-apps permission, no handler, etc., so
     * its result must be inspected or a failed handoff looks identical to a successful one — the
     * explicit [InstallResult] states here play that same role, checked by the caller rather than
     * assumed.
     */
    fun requestInstall(file: File): InstallResult {
        if (!context.packageManager.canRequestPackageInstalls()) {
            return InstallResult.PermissionRequired
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            InstallResult.Started
        } catch (_: ActivityNotFoundException) {
            InstallResult.NoHandler
        }
    }

    /** Redirects to the OS settings screen for granting this app "install unknown apps". Not
     * present in the Dart client (which has no [InstallResult.PermissionRequired] equivalent and
     * just surfaces a generic download-failed error) — added here since native Android's install
     * intent needs this permission to succeed at all, and the manifest already declares
     * `REQUEST_INSTALL_PACKAGES` for it. */
    fun openUnknownSourcesSettings() {
        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    /**
     * `market://` fallback with an HTTPS Play Store fallback of its own, using the `<queries>`
     * declarations already in the manifest. Not present in the Dart client at all (no
     * `market://`/Play Store usage anywhere in its update flow) — added defensively here for the
     * [InstallResult.NoHandler] case (no APK-install-capable activity on the device), since the
     * manifest's `<queries>` block was already provisioned for it. Returns false if neither the
     * Play Store app nor a browser is available to handle it.
     */
    fun openPlayStore(): Boolean {
        val marketIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("market://details?id=${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(marketIntent)
            true
        } catch (_: ActivityNotFoundException) {
            val httpsIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://play.google.com/store/apps/details?id=${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(httpsIntent)
                true
            } catch (_: ActivityNotFoundException) {
                false
            }
        }
    }

    companion object {
        /** After this many failed attempts, the update overlay stops offering Retry. Mirrors the
         * Dart client's `maxDownloadRetries` constant (update_downloader.dart). */
        const val MAX_DOWNLOAD_RETRIES = 3
    }
}
