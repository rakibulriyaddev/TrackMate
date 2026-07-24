---
title: signal_r_service.dart
type: file
dart_path: lib/core/services/signal_r_service.dart
---

# signal_r_service.dart

## Purpose

Thin wrapper around the `signalr_netcore` `HubConnection`. Manages a single WebSocket connection to `/hubs/chat`, deserialises incoming `NewMessage`/`MessagesRead`/`MessageDelivered` events into value objects, and exposes each as its own broadcast `Stream`. Consumers subscribe and filter by `conversationId`.

## Key Classes

**`MessagesReadEvent`** — `{conversationId, userId, lastReadMessageOrder}`. Broadcast when any conversation member reads up to `lastReadMessageOrder`; the sender's client uses it to flip its own messages' ticks to "seen".

**`MessageDeliveredEvent`** — `{conversationId, messageId}`. Broadcast to a sender once a recipient's client has acked live receipt of `messageId`; flips that message's tick to "delivered".

**`SignalRService`**

| Member | Type | Description |
|--------|------|-------------|
| `_connection` | `HubConnection?` | The underlying SignalR connection; null when disconnected |
| `_controller` | `StreamController<ChatMessage>` | Broadcast stream controller — multiple listeners allowed |
| `_messagesReadController` | `StreamController<MessagesReadEvent>` | Broadcast stream for `MessagesRead` events |
| `_messageDeliveredController` | `StreamController<MessageDeliveredEvent>` | Broadcast stream for `MessageDelivered` events |
| `onNewMessage` | `Stream<ChatMessage>` | Public stream; subscribers filter by `conversationId` |
| `onMessagesRead` | `Stream<MessagesReadEvent>` | Public stream — see [[../../05_Conversation/frontend/chat_tab\|chat_tab.dart]]'s seen-tick logic |
| `onMessageDelivered` | `Stream<MessageDeliveredEvent>` | Public stream — see [[../../05_Conversation/frontend/chat_tab\|chat_tab.dart]]'s delivered-tick logic |
| `isConnected` | `bool` | True when `_connection.state == Connected` |

## Key Methods

| Method | Description |
|--------|-------------|
| `connect(Future<String> Function() getToken)` | Builds the `HubConnection` with `accessTokenFactory: getToken`, registers the `"NewMessage"`, `"MessagesRead"`, and `"MessageDelivered"` handlers, calls `start()`. No-op if already connected; if a connect attempt is already in flight, returns that same `Future` instead of racing a second one. Both the initial-connect failure path and `onclose` now `debugPrint` before rescheduling — previously fully silent, which made a dead hub indistinguishable from a working one short of attaching a debugger. |
| `ackDelivered(conversationId, messageId, senderId)` | Invokes the hub method `AckDelivered` so [[../../05_Conversation/backend/ChatHub\|ChatHub]] relays a `MessageDelivered` event back to `senderId`. Best-effort — failures are swallowed, same pattern as `ChatApiClient.markAsRead`; a dropped ack just leaves that message's tick at "sent" until the peer's next `MarkAsRead` (which implies delivered too). Called from [[../../04_Home/frontend/home_screen\|home_screen.dart]]'s global `onNewMessage` listener, not from `ChatTab`, so delivery is acked even when that conversation's screen isn't open. |
| `disconnect()` | Marks the disconnect as manual (suppresses auto-reconnect), resets the retry counter, calls `stop()` and nulls the connection. |

## Data Flow / Sequence

```
signalRConnectionProvider calls connect(getToken)
    ↓ connect(): isConnected? → no-op.  Already connecting? → return in-flight Future.
    ↓ _connectInternal(getToken):
        HubConnectionBuilder
            .withUrl(baseUrl/hubs/chat, accessTokenFactory: getToken)
            .withAutomaticReconnect()
            .build()
        connection.on("NewMessage", handler)
             deserialise args[0] → ChatMessage (isSystem = senderId == "system")
             _controller.add(message)
        connection.on("MessagesRead", handler)
             deserialise args[0] → MessagesReadEvent → _messagesReadController.add(...)
        connection.on("MessageDelivered", handler)
             deserialise args[0] → MessageDeliveredEvent → _messageDeliveredController.add(...)
        connection.onclose(...) → _scheduleReconnect()
        connection.start()
        on success → _retryCount = 0

ChatTab / HomeScreen
    ↓ ref.read(signalRServiceProvider).onNewMessage
         .where((m) => m.conversationId == id)   ← ChatTab only
         .listen(...)
```

### Reconnect path

```
onclose fires (either: a live connection dropped, or the very first start() threw)
    ↓ _scheduleReconnect()
        _retryCount >= 3? → give up silently, no more auto-retry
        else → _retryCount++, Future.delayed(5s) → connect(_getToken) again
    ↓ connect() success → _retryCount reset to 0
```

## Notes

- `getToken` is a **callback re-invoked on every (re)connect attempt** — including ones `withAutomaticReconnect()` makes internally — never a token value frozen at the first `connect()` call. This matters because the caller ([[signal_r_provider]]) reads the token fresh from secure storage each time, so a silently-rotated access token (Dio's 401 refresh interceptor) is always picked up, never a stale one.
- `withAutomaticReconnect()` only retries for a bounded window on its own (defaults to ~42s across 4 attempts) then gives up permanently and fires `onclose` — without the app-level retry loop here, a single dropped connection (backgrounding, Doze, network blip) would end live delivery until the app restarts.
- The app-level retry loop is capped at **3 consecutive attempts** (`_maxRetries`), 5s apart. After 3 straight failures it stops on its own — further recovery needs an explicit `connect()` call from outside (auth-state change, app relaunch), not an unbounded background loop. The counter resets to 0 on any successful connection or on `disconnect()`.
- **Real incident**: a device had valid REST auth (Dio token set) but `signalRConnectionProvider` never called `connect()` at all, because `authStateProvider.valueOrNull` was null — `getStoredUser()` in [[../../03_Entry/frontend/auth_repository|auth_repository.dart]] used to require 4 storage fields non-null, and a stale/partial one nulled out the whole `AuthUser` while REST kept working off the token alone. Zero negotiate attempts ever hit the server; the retry loop above never even started since it's gated behind that null check, not something this file could self-heal. Confirmed via server access logs (real REST traffic, zero `/hubs/chat/negotiate` hits) plus a debug-attached run. Fixed at the source in `auth_repository.dart`, not here — this file's retry loop was working as designed the whole time.
- `connect()`'s in-flight guard (`_connecting`) exists because two callers can race: the auth-driven provider and the retry timer. Without it, both could build a fresh `HubConnection` concurrently and the second would silently orphan the first's socket.
- The `_controller` is a **broadcast** stream so multiple screens (e.g. `ChatTab` and `HomeScreen`) can listen simultaneously without conflict, and it survives reconnects (only `_connection` itself is rebuilt). Same broadcast pattern for `_messagesReadController`/`_messageDeliveredController`.
- `MessagesRead`/`MessageDelivered` deliberately never became a single combined event — they arrive from two entirely different triggers (a REST `MarkAsRead` call vs. a live hub-to-hub ack) and are consumed differently (`MessagesRead` sets a per-conversation watermark; `MessageDelivered` adds one message id to a set).
- Date parsing uses `DateTime.tryParse` with a `DateTime.now()` fallback to avoid crashes on malformed server timestamps.

## Dependencies

- [[../constants/api_constants]] — `ApiConstants.baseUrl`
- [[../../features/chat/domain/chat_message]] — `ChatMessage`
- Wired up as a Riverpod singleton by [[signal_r_provider]]
