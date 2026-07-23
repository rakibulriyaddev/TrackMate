---
title: signal_r_service.dart
type: file
dart_path: lib/core/services/signal_r_service.dart
---

# signal_r_service.dart

## Purpose

Thin wrapper around the `signalr_netcore` `HubConnection`. Manages a single WebSocket connection to `/hubs/chat`, deserialises incoming `NewMessage` events into `ChatMessage` objects, and exposes them as a broadcast `Stream`. Consumers subscribe to `onNewMessage` and filter by `conversationId`.

## Key Class

**`SignalRService`**

| Member | Type | Description |
|--------|------|-------------|
| `_connection` | `HubConnection?` | The underlying SignalR connection; null when disconnected |
| `_controller` | `StreamController<ChatMessage>` | Broadcast stream controller — multiple listeners allowed |
| `onNewMessage` | `Stream<ChatMessage>` | Public stream; subscribers filter by `conversationId` |
| `isConnected` | `bool` | True when `_connection.state == Connected` |

## Key Methods

| Method | Description |
|--------|-------------|
| `connect(Future<String> Function() getToken)` | Builds the `HubConnection` with `accessTokenFactory: getToken`, registers the `"NewMessage"` handler, calls `start()`. No-op if already connected; if a connect attempt is already in flight, returns that same `Future` instead of racing a second one. |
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
- `connect()`'s in-flight guard (`_connecting`) exists because two callers can race: the auth-driven provider and the retry timer. Without it, both could build a fresh `HubConnection` concurrently and the second would silently orphan the first's socket.
- The `_controller` is a **broadcast** stream so multiple screens (e.g. `ChatTab` and `HomeScreen`) can listen simultaneously without conflict, and it survives reconnects (only `_connection` itself is rebuilt).
- Date parsing uses `DateTime.tryParse` with a `DateTime.now()` fallback to avoid crashes on malformed server timestamps.

## Dependencies

- [[../constants/api_constants]] — `ApiConstants.baseUrl`
- [[../../features/chat/domain/chat_message]] — `ChatMessage`
- Wired up as a Riverpod singleton by [[signal_r_provider]]
