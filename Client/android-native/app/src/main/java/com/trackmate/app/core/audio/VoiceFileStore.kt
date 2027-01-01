package com.trackmate.app.core.audio

import android.content.Context
import com.trackmate.app.data.remote.ChatApi
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Where voice audio lives on this device. Two places with different lifetimes:
 * - **recordings** (`filesDir`) — made here and not sent yet. Durable, so a voice message queued
 *   offline survives the process, like the rest of `ChatOutboxRepository`'s queue.
 * - **cache** (`cacheDir`) — audio of messages that exist on the server, by message id. Anything
 *   here can be downloaded again, so it's capped and wiped on logout.
 */
@Singleton
class VoiceFileStore @Inject constructor(
    @ApplicationContext context: Context,
    private val chatApi: ChatApi,
) {
    private val recordingsDir = File(context.filesDir, "voice_outbox")
    private val cacheDir = File(context.cacheDir, "voice")
    private val downloadMutex = Mutex()

    fun newRecording(): File {
        recordingsDir.mkdirs()
        return File(recordingsDir, "${UUID.randomUUID()}.m4a")
    }

    /** The cached audio of a message, downloading it first if needed. */
    suspend fun fetch(conversationId: String, messageId: String): File = withContext(Dispatchers.IO) {
        downloadMutex.withLock {
            val target = cacheFile(messageId)
            if (target.exists()) {
                target.setLastModified(System.currentTimeMillis()) // recently used — see trimCache
                return@withLock target
            }
            cacheDir.mkdirs()
            // Via a temp file, so an interrupted download is never mistaken for the whole clip.
            val partial = File(cacheDir, "$messageId.part")
            try {
                chatApi.downloadVoice(conversationId, messageId).use { body ->
                    partial.outputStream().use { body.byteStream().copyTo(it) }
                }
                if (!partial.renameTo(target)) throw IOException("Couldn't store the voice message.")
            } finally {
                partial.delete()
            }
            trimCache()
            target
        }
    }

    /** A sent recording becomes the cached audio of the message the server created from it, so
     * playing your own message never downloads it. */
    fun adoptSent(recording: File, messageId: String) {
        cacheDir.mkdirs()
        if (!recording.renameTo(cacheFile(messageId))) recording.delete()
    }

    fun removeCached(messageId: String) {
        cacheFile(messageId).delete()
    }

    fun clearCache() {
        cacheDir.deleteRecursively()
    }

    /** Deletes recordings nothing refers to any more (the app was killed mid-recording). The age
     * check keeps clear of one being made right now. */
    fun pruneRecordings(keep: Set<String>) {
        val cutoff = System.currentTimeMillis() - ORPHAN_AGE_MS
        recordingsDir.listFiles()?.forEach { file ->
            if (file.path !in keep && file.lastModified() < cutoff) file.delete()
        }
    }

    private fun cacheFile(messageId: String) = File(cacheDir, "$messageId.m4a")

    private fun trimCache() {
        val files = cacheDir.listFiles()?.sortedByDescending { it.lastModified() } ?: return
        var total = 0L
        files.forEachIndexed { index, file ->
            total += file.length()
            if (index > 0 && total > MAX_CACHE_BYTES) file.delete() // never the newest one
        }
    }

    private companion object {
        const val MAX_CACHE_BYTES = 50L * 1024 * 1024
        const val ORPHAN_AGE_MS = 24L * 60 * 60 * 1000
    }
}
