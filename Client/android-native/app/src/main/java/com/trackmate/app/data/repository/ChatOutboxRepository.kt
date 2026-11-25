package com.trackmate.app.data.repository

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import com.trackmate.app.data.realtime.ChatHubClient
import com.trackmate.app.domain.model.ChatMessage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** One queued-but-not-yet-sent chat message. Mirrors the Dart client's `_PendingSend`. */
@Serializable
data class PendingSend(
    @SerialName("localId") val localId: String,
    @SerialName("conversationId") val conversationId: String,
    @SerialName("text") val text: String,
    @SerialName("replyToMessageId") val replyToMessageId: String? = null,
    /** Stable across every retry of this same queued send — lets the server recognize a retry
     * that already succeeded and the live `NewMessage` echo find-and-replace this exact
     * placeholder. Defaults to a fresh id only so a queue file persisted before this field
     * existed still decodes; a freshly [enqueue]d item always supplies its own. */
    @SerialName("clientMessageId") val clientMessageId: String = UUID.randomUUID().toString(),
    /** Non-null for a thread reply. Defaulted so queue files persisted before threads still decode. */
    @SerialName("threadRootId") val threadRootId: String? = null,
    @SerialName("mentionedUserIds") val mentionedUserIds: List<String> = emptyList(),
)

/**
 * Queues a chat message when it fails to send because the device has no connectivity, instead
 * of dropping it — [com.trackmate.app.ui.conversation.ConversationViewModel] appends an
 * optimistic `isPending` placeholder and hands it here; this then retries automatically once
 * connectivity or the SignalR hub comes back, emitting the real server message via
 * [sentEvents] so the caller can swap the placeholder in.
 *
 * Persisted to a JSON file under app-private storage (mirrors the Dart client's
 * `getApplicationSupportDirectory()`-backed `chat_outbox.json`) so a message queued when the
 * process is killed before it flushes is still sent on next launch instead of disappearing.
 *
 * App-scoped singleton — lives for the process lifetime, like the Dart client's
 * `chatOutboxServiceProvider`, so its `ConnectivityManager.NetworkCallback` registration is
 * never explicitly torn down.
 */
@Singleton
class ChatOutboxRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val chatRepository: ChatRepository,
    private val chatHubClient: ChatHubClient,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val queue = mutableListOf<PendingSend>()
    private val json = Json { ignoreUnknownKeys = true }
    private var flushing = false

    private val _sentEvents = MutableSharedFlow<Pair<String, ChatMessage>>(extraBufferCapacity = 16)
    /** localId -> the real server message that replaced it. */
    val sentEvents: SharedFlow<Pair<String, ChatMessage>> = _sentEvents.asSharedFlow()

    private val _sendFailed = MutableSharedFlow<String>(extraBufferCapacity = 16)
    /** localId of a queued send that permanently failed (a 4xx that retrying won't fix) and has
     * been dequeued — as opposed to a transient failure, which stays queued silently. */
    val sendFailed: SharedFlow<String> = _sendFailed.asSharedFlow()

    init {
        chatHubClient.reconnected.onEach { flush() }.launchIn(scope)
        registerConnectivityCallback()
        scope.launch {
            restore()
            flush()
        }
    }

    /**
     * Adds [text] to the persisted queue and tries to flush right away — connectivity/the hub
     * may already be back up by the time this is called (e.g. a one-off timeout rather than a
     * real outage), so this doesn't wait for the next connectivity/reconnect transition event.
     */
    fun enqueue(
        localId: String,
        conversationId: String,
        text: String,
        replyToMessageId: String?,
        clientMessageId: String,
        threadRootId: String? = null,
        mentionedUserIds: List<String> = emptyList(),
    ) {
        scope.launch {
            mutex.withLock {
                queue.add(
                    PendingSend(localId, conversationId, text, replyToMessageId, clientMessageId, threadRootId, mentionedUserIds),
                )
            }
            persist()
            flush()
        }
    }

    suspend fun flush() {
        val shouldRun = mutex.withLock {
            if (flushing || queue.isEmpty()) false else { flushing = true; true }
        }
        if (!shouldRun) return
        try {
            // Iterate a snapshot — a send that fails re-enters `queue` unchanged (it was never
            // removed), which would otherwise loop forever in-place if we iterated `queue` live
            // while retrying items that keep failing.
            val snapshot = mutex.withLock { queue.toList() }
            for (pending in snapshot) {
                try {
                    val real = chatRepository.sendMessage(
                        conversationId = pending.conversationId,
                        text = pending.text,
                        replyToMessageId = pending.replyToMessageId,
                        clientMessageId = pending.clientMessageId,
                        threadRootId = pending.threadRootId,
                        mentionedUserIds = pending.mentionedUserIds,
                        silent = true,
                    )
                    mutex.withLock { queue.remove(pending) }
                    persist()
                    _sentEvents.emit(pending.localId to real)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: HttpException) {
                    // A 4xx won't succeed on blind retry (bad request, conversation gone,
                    // auth irrecoverable) — dequeue and surface it instead of retrying forever
                    // indistinguishably from a transient outage. A 5xx is left queued below,
                    // same as any other failure, since the server may recover. 429 (per-user
                    // send rate limit) is transient too — leave it queued for the next flush.
                    if (e.code() in 400..499 && e.code() != 429) {
                        mutex.withLock { queue.remove(pending) }
                        persist()
                        _sendFailed.emit(pending.localId)
                    }
                } catch (_: Exception) {
                    // Still offline (or the retry itself failed) — leave it queued for the next
                    // connectivity/reconnect trigger.
                }
            }
        } finally {
            mutex.withLock { flushing = false }
        }
    }

    private suspend fun persist() {
        val snapshot = mutex.withLock { queue.toList() }
        withContext(Dispatchers.IO) {
            runCatching { queueFile().writeText(json.encodeToString(snapshot)) }
            // Best-effort — a failed write just means this queue entry behaves like before
            // persistence existed (lost if the app is killed before it flushes).
        }
    }

    private suspend fun restore() {
        withContext(Dispatchers.IO) {
            runCatching {
                val file = queueFile()
                if (!file.exists()) return@runCatching
                val restored = json.decodeFromString<List<PendingSend>>(file.readText())
                mutex.withLock { queue.addAll(restored) }
            }
            // Corrupt or unreadable file — start with an empty queue, same as the Dart client.
        }
    }

    private fun queueFile(): File = File(context.filesDir, "chat_outbox.json")

    private fun registerConnectivityCallback() {
        val connectivityManager = context.getSystemService(ConnectivityManager::class.java) ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                // The hub's own reconnect loop retries indefinitely (see ChatHubClient's
                // reconnect doc), but may still be mid-backoff — up to 60s between attempts —
                // when connectivity actually comes back. forceReconnect() collapses that wait to
                // immediate; it's a no-op if already connected, so safe to call unconditionally
                // on every network-available.
                chatHubClient.forceReconnect()
                scope.launch { flush() }
            }
        }
        runCatching { connectivityManager.registerDefaultNetworkCallback(callback) }
    }
}

/** Builds a locally unique placeholder ID for an optimistic outbox message — never sent to the
 * server, only used to find-and-replace it later. Mirrors the Dart client's `pendingMessageId()`. */
fun pendingMessageId(): String = "pending-${UUID.randomUUID()}"
