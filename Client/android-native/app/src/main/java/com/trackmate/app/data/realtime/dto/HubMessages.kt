package com.trackmate.app.data.realtime.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray

/**
 * SignalR JSON Hub Protocol handshake request — sent as the very first frame right after the
 * WebSocket opens, terminated by the record separator (0x1E), before any other message may be
 * sent or is expected. Mirrors what `signalr_netcore` (the Dart client's library) does
 * internally; there is no maintained equivalent for Kotlin, hence this hand-rolled subset.
 */
@Serializable
data class HandshakeRequest(
    @SerialName("protocol") val protocol: String = "json",
    @SerialName("version") val version: Int = 1,
)

/**
 * Handshake response — an empty JSON object (`{}`) on success, or an object with a non-null
 * [error] if the server rejected the handshake (e.g. unsupported protocol/version). No other
 * message may be sent/received before this arrives.
 */
@Serializable
data class HandshakeResponse(
    @SerialName("error") val error: String? = null,
)

/**
 * Generic envelope for every post-handshake frame. [type] is the discriminator used to decide
 * how to interpret the rest of the frame before touching [arguments] (kept as a raw [JsonArray]
 * so a single envelope shape covers all three server->client invocations this hub actually
 * sends, each with a different payload shape):
 * - 1 = Invocation (has [target] + [arguments]; a client->server invocation may also carry an
 *   `invocationId`, though this app's only client->server call — `AckDelivered` — is fire-and-forget)
 * - 6 = Ping (server keepalive; see [PingFrame])
 * - 7 = Close (server is tearing down the connection; [error] may explain why)
 *
 * Types 2-5 (StreamItem/Completion/StreamInvocation/CancelInvocation) are part of the full
 * protocol but unused by this hub's surface (no streaming methods) and are ignored if ever seen.
 */
@Serializable
data class HubEnvelope(
    @SerialName("type") val type: Int,
    @SerialName("target") val target: String? = null,
    @SerialName("invocationId") val invocationId: String? = null,
    @SerialName("arguments") val arguments: JsonArray? = null,
    @SerialName("error") val error: String? = null,
    @SerialName("allowReconnect") val allowReconnect: Boolean? = null,
)

/** Type-6 ping frame — sent by us in reply to the server's own ping (see [HubEnvelope] type 6). */
@Serializable
data class PingFrame(
    @SerialName("type") val type: Int = 6,
)

/**
 * Type-1 invocation frame sent client->server. No `invocationId` — this hub's only
 * client-invokable method, `AckDelivered`, is fire-and-forget (the Dart client never awaits a
 * completion frame for it either), so a bare invocation with no id is sufficient.
 */
@Serializable
data class InvocationRequest(
    @SerialName("type") val type: Int = 1,
    @SerialName("target") val target: String,
    @SerialName("arguments") val arguments: List<String>,
)

/** Payload of a `MessagesRead` invocation's `arguments[0]` — mirrors `MessagesReadEvent` server-side. */
@Serializable
data class MessagesReadPayload(
    @SerialName("conversationId") val conversationId: String = "",
    @SerialName("userId") val userId: String = "",
    @SerialName("lastReadMessageOrder") val lastReadMessageOrder: Int = 0,
)

/** Payload of a `MessageDelivered` invocation's `arguments[0]`. */
@Serializable
data class MessageDeliveredPayload(
    @SerialName("conversationId") val conversationId: String = "",
    @SerialName("messageId") val messageId: String = "",
)
