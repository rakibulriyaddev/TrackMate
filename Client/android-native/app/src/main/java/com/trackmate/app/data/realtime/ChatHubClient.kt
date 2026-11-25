package com.trackmate.app.data.realtime

import android.util.Log
import com.trackmate.app.BuildConfig
import com.trackmate.app.core.network.WebSocketClient
import com.trackmate.app.core.storage.TokenStore
import com.trackmate.app.data.realtime.dto.HandshakeRequest
import com.trackmate.app.data.realtime.dto.HandshakeResponse
import com.trackmate.app.data.realtime.dto.HubEnvelope
import com.trackmate.app.data.realtime.dto.InvocationRequest
import com.trackmate.app.data.realtime.dto.MessageDeliveredPayload
import com.trackmate.app.data.realtime.dto.MessagesReadPayload
import com.trackmate.app.data.realtime.dto.PingFrame
import com.trackmate.app.data.remote.dto.MessageDto
import com.trackmate.app.domain.model.MessageDeliveredEvent
import com.trackmate.app.domain.model.MessagesReadEvent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import javax.inject.Inject
import javax.inject.Singleton

enum class ConnectionState { DISCONNECTED, CONNECTING, CONNECTED }

private const val TAG = "ChatHubClient"

/** The SignalR JSON Hub Protocol frame separator — every frame (handshake and otherwise) is
 * terminated by this character; a single WebSocket text frame may contain several. */
private const val RECORD_SEPARATOR = '\u001E'

/**
 * Hand-rolled minimal SignalR JSON Hub Protocol client over a raw OkHttp [okhttp3.WebSocket] —
 * there is no maintained SignalR client for Kotlin/Java. Implements only the subset this app's
 * hub (`/hubs/chat`, [com.trackmate.app.data.remote] contract) actually uses: the handshake,
 * type-1 invocation dispatch for `NewMessage`/`MessagesRead`/`MessageDelivered`/`MessageUpdated` plus the
 * client->server `AckDelivered` call, and type-6 ping. Ported behaviorally from the Dart
 * client's `SignalRService` (reconnect/backoff/token-refresh semantics), see that file's
 * doc comments for the reasoning behind each design choice mirrored here.
 *
 * UNTESTED against a live server/device — see Phase 5 report. The frame parsing was written
 * and re-checked carefully against the SignalR JSON Hub Protocol spec, but this class has not
 * been exercised against a real ChatHub connection this session.
 */
@Singleton
class ChatHubClient @Inject constructor(
    private val tokenStore: TokenStore,
    @WebSocketClient private val okHttpClient: OkHttpClient,
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val connectMutex = Mutex()

    private var webSocket: WebSocket? = null
    private var manuallyDisconnected = false
    private var retryCount = 0
    private var hasConnectedBefore = false

    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _newMessages = MutableSharedFlow<MessageDto>(extraBufferCapacity = 32)
    val newMessages: SharedFlow<MessageDto> = _newMessages.asSharedFlow()

    private val _messagesRead = MutableSharedFlow<MessagesReadEvent>(extraBufferCapacity = 16)
    val messagesRead: SharedFlow<MessagesReadEvent> = _messagesRead.asSharedFlow()

    private val _messageDelivered = MutableSharedFlow<MessageDeliveredEvent>(extraBufferCapacity = 16)
    val messageDelivered: SharedFlow<MessageDeliveredEvent> = _messageDelivered.asSharedFlow()

    /** Full current state of a message after an edit, delete, reaction change or thread-summary
     * change (reply count / last reply time on a thread root) — replace it by id. */
    private val _messageUpdated = MutableSharedFlow<MessageDto>(extraBufferCapacity = 32)
    val messageUpdated: SharedFlow<MessageDto> = _messageUpdated.asSharedFlow()

    /** Fires only on an actual *re*connect (not the very first successful connect) — the
     * "we're back online" signal [com.trackmate.app.data.repository.ChatOutboxRepository]
     * listens to, mirroring the Dart client's `onReconnected`. */
    private val _reconnected = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val reconnected: SharedFlow<Unit> = _reconnected.asSharedFlow()

    fun isConnected(): Boolean = _connectionState.value == ConnectionState.CONNECTED

    /**
     * Opens the hub connection, awaiting the handshake response before returning. Re-reads the
     * access token from [tokenStore] fresh on every call — including internal reconnect
     * attempts — so a rotated token is always picked up, never a stale captured value.
     *
     * Single-flight via [connectMutex]: a caller that arrives while a connect attempt is
     * already in progress simply waits for that attempt to finish (then returns immediately if
     * it succeeded, or piggybacks a fresh attempt if it didn't) rather than racing it into a
     * second socket. Failures are swallowed here (logged + rescheduled) rather than thrown —
     * mirrors the Dart client's `connect().catchError`, since a failed *first* attempt never
     * reaches the close listener otherwise.
     */
    suspend fun connect() {
        if (isConnected()) return
        connectMutex.withLock {
            if (isConnected()) return@withLock
            manuallyDisconnected = false
            _connectionState.value = ConnectionState.CONNECTING
            try {
                doConnect()
                _connectionState.value = ConnectionState.CONNECTED
                if (hasConnectedBefore) _reconnected.tryEmit(Unit)
                hasConnectedBefore = true
                retryCount = 0
            } catch (e: Exception) {
                Log.w(TAG, "connect() failed, will retry (retryCount=$retryCount)", e)
                webSocket?.cancel()
                webSocket = null
                _connectionState.value = ConnectionState.DISCONNECTED
                scheduleReconnect()
            }
        }
    }

    private suspend fun doConnect() {
        val token = tokenStore.accessToken
        if (token.isNullOrEmpty()) throw IllegalStateException("No access token available for ChatHubClient.connect()")

        val url = BuildConfig.API_BASE_URL.toHttpUrl().newBuilder()
            .addPathSegments("hubs/chat")
            .addQueryParameter("access_token", token)
            .build()
        val request = Request.Builder().url(url).build()

        val handshakeDeferred = CompletableDeferred<Unit>()
        val socket = okHttpClient.newWebSocket(request, HubListener(handshakeDeferred))
        webSocket = socket
        try {
            withTimeout(HANDSHAKE_TIMEOUT_MS) { handshakeDeferred.await() }
        } catch (e: TimeoutCancellationException) {
            socket.cancel()
            throw e
        }
    }

    /**
     * Retries indefinitely — never permanently gives up while [manuallyDisconnected] is false.
     * [retryCount] indexes [RECONNECT_BACKOFF_MS] (clamped at its last entry), so the delay
     * climbs 5s -> 10s -> 20s -> 40s -> 60s and then holds at 60s for as long as the outage
     * lasts, rather than capping attempts and going permanently silent — a fixed attempt cap
     * previously meant a hub that died while the app stayed foregrounded with good connectivity
     * (e.g. a server restart) never recovered on its own for the rest of that session.
     */
    private fun scheduleReconnect() {
        if (manuallyDisconnected) return
        val delayMs = RECONNECT_BACKOFF_MS[retryCount.coerceAtMost(RECONNECT_BACKOFF_MS.lastIndex)]
        retryCount++
        scope.launch {
            kotlinx.coroutines.delay(delayMs)
            if (manuallyDisconnected || isConnected()) return@launch
            connect() // failure inside connect() reschedules itself again
        }
    }

    /** For callers that want to force an immediate reconnect attempt outside the normal
     * backoff schedule — e.g. app foreground resume or connectivity regain — jumping the queue
     * (bypassing whatever backoff wait is currently pending) and resetting the backoff to its
     * fastest cadence, since a foreground-resume/connectivity-regain signal is itself a reason
     * to believe conditions may have improved and a fresh fast probe is worth it. */
    fun forceReconnect() {
        if (isConnected()) return
        retryCount = 0
        scope.launch { connect() }
    }

    /**
     * Tells the sender their message reached this device. Best-effort — a dropped ack just
     * means that message's tick stays at "sent" until the peer's next MarkAsRead (which
     * implies delivered too), matching the Dart client's `ackDelivered`.
     */
    fun ackDelivered(conversationId: String, messageId: String, senderId: String) {
        try {
            val frame = InvocationRequest(target = "AckDelivered", arguments = listOf(conversationId, messageId, senderId))
            sendFrame(json.encodeToString(InvocationRequest.serializer(), frame))
        } catch (e: Exception) {
            // Non-critical — ignore silently, same as the Dart client. Logged at debug only
            // since this is expected to happen occasionally (e.g. mid-flight disconnect).
            Log.d(TAG, "ackDelivered failed (non-critical)", e)
        }
    }

    fun disconnect() {
        manuallyDisconnected = true
        retryCount = 0
        webSocket?.close(1000, "client disconnect")
        webSocket = null
        _connectionState.value = ConnectionState.DISCONNECTED
    }

    private fun sendFrame(json: String) {
        webSocket?.send(json + RECORD_SEPARATOR)
    }

    private fun handleDisconnect(socket: WebSocket, handshakeDeferred: CompletableDeferred<Unit>) {
        // Ignore callbacks from a socket that's no longer the active one (e.g. a stale
        // callback firing after a newer connect() attempt already replaced it).
        if (webSocket !== socket) return
        webSocket = null
        if (!handshakeDeferred.isCompleted) {
            handshakeDeferred.completeExceptionally(IllegalStateException("WebSocket closed before handshake completed"))
        }
        _connectionState.value = ConnectionState.DISCONNECTED
        scheduleReconnect()
    }

    private inner class HubListener(
        private val handshakeDeferred: CompletableDeferred<Unit>,
    ) : WebSocketListener() {
        private var handshakeCompleted = false

        override fun onOpen(webSocket: WebSocket, response: Response) {
            val handshake = json.encodeToString(HandshakeRequest.serializer(), HandshakeRequest())
            webSocket.send(handshake + RECORD_SEPARATOR)
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            // A single WebSocket text frame may contain multiple hub-protocol messages
            // concatenated back to back — split on the record separator and process in order.
            text.split(RECORD_SEPARATOR).filter { it.isNotEmpty() }.forEach { segment ->
                if (!handshakeCompleted) {
                    handshakeCompleted = true
                    handleHandshakeResponse(segment)
                } else {
                    handleFrame(webSocket, segment)
                }
            }
        }

        private fun handleHandshakeResponse(segment: String) {
            try {
                val response = json.decodeFromString(HandshakeResponse.serializer(), segment)
                if (response.error != null) {
                    handshakeDeferred.completeExceptionally(IllegalStateException("Handshake rejected: ${response.error}"))
                } else {
                    handshakeDeferred.complete(Unit)
                }
            } catch (e: Exception) {
                Log.w(TAG, "handshake response decode failed", e)
                handshakeDeferred.completeExceptionally(e)
            }
        }

        private fun handleFrame(webSocket: WebSocket, segment: String) {
            val envelope = try {
                json.decodeFromString(HubEnvelope.serializer(), segment)
            } catch (e: Exception) {
                // Malformed/unrecognized frame — don't crash the socket over it. Logged without
                // the segment itself, which may carry chat message content.
                Log.w(TAG, "malformed hub frame, dropped", e)
                return
            }
            when (envelope.type) {
                1 -> handleInvocation(envelope)
                6 -> {
                    // Server keepalive ping. Reply in kind — ASP.NET Core's hub keeps a
                    // ClientTimeoutInterval (default 30s) and drops the connection if it
                    // hears nothing from the client in that window; echoing the ping back
                    // is the cheapest way to keep the connection alive from the client
                    // side without inventing a separate client-driven ping timer. Purely
                    // best-effort — a dropped reply here just means the *server* may
                    // eventually time the connection out, which the existing onClosed/
                    // onFailure -> scheduleReconnect() path already handles.
                    try {
                        webSocket.send(json.encodeToString(PingFrame.serializer(), PingFrame()) + RECORD_SEPARATOR)
                    } catch (e: Exception) {
                        Log.d(TAG, "ping reply failed (non-critical)", e)
                    }
                }
                7 -> {
                    // Server-initiated close. No extra action needed here — the socket
                    // tearing down fires onClosing/onClosed/onFailure, which already runs
                    // scheduleReconnect() (unless this was a manual disconnect).
                }
                else -> Unit // Types 2-5 (streaming) are unused by this hub's surface.
            }
        }

        private fun handleInvocation(envelope: HubEnvelope) {
            val payload = envelope.arguments?.firstOrNull() ?: return
            when (envelope.target) {
                "NewMessage" -> {
                    val dto = runCatching { json.decodeFromJsonElement<MessageDto>(payload) }
                        .onFailure { Log.w(TAG, "NewMessage payload decode failed, message dropped", it) }
                        .getOrNull() ?: return
                    _newMessages.tryEmit(dto)
                }
                "MessagesRead" -> {
                    val dto = runCatching { json.decodeFromJsonElement<MessagesReadPayload>(payload) }
                        .onFailure { Log.w(TAG, "MessagesRead payload decode failed, event dropped", it) }
                        .getOrNull() ?: return
                    _messagesRead.tryEmit(MessagesReadEvent(dto.conversationId, dto.userId, dto.lastReadMessageOrder))
                }
                "MessageDelivered" -> {
                    val dto = runCatching { json.decodeFromJsonElement<MessageDeliveredPayload>(payload) }
                        .onFailure { Log.w(TAG, "MessageDelivered payload decode failed, event dropped", it) }
                        .getOrNull() ?: return
                    _messageDelivered.tryEmit(MessageDeliveredEvent(dto.conversationId, dto.messageId))
                }
                "MessageUpdated" -> {
                    val dto = runCatching { json.decodeFromJsonElement<MessageDto>(payload) }
                        .onFailure { Log.w(TAG, "MessageUpdated payload decode failed, event dropped", it) }
                        .getOrNull() ?: return
                    _messageUpdated.tryEmit(dto)
                }
                else -> Unit // Unknown target — ignore.
            }
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            webSocket.close(code, reason)
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            handleDisconnect(webSocket, handshakeDeferred)
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            handleDisconnect(webSocket, handshakeDeferred)
        }
    }

    companion object {
        private const val HANDSHAKE_TIMEOUT_MS = 15_000L

        // Not a compile-time const — arrays aren't allowed as Kotlin const vals. Indexed by
        // retryCount (clamped at the last entry) in scheduleReconnect(): 5s -> 10s -> 20s ->
        // 40s -> 60s, then holds at 60s indefinitely rather than ever giving up.
        private val RECONNECT_BACKOFF_MS = longArrayOf(5_000L, 10_000L, 20_000L, 40_000L, 60_000L)
    }
}
