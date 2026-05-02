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
| `connect(String token)` | Builds the `HubConnection` with `accessTokenFactory`, registers the `"NewMessage"` handler, calls `start()`. No-op if already connected. |
| `disconnect()` | Calls `stop()` and nulls the connection. |

## Data Flow / Sequence

```
signalRConnectionProvider calls connect(user.token)
    ↓ HubConnectionBuilder
        .withUrl(baseUrl/hubs/chat, accessTokenFactory: () => token)
        .withAutomaticReconnect()
        .build()
    ↓ connection.on("NewMessage", handler)
         deserialise args[0] → ChatMessage (isSystem = senderId == "system")
         _controller.add(message)
    ↓ connection.start()

ChatTab / HomeScreen
    ↓ ref.read(signalRServiceProvider).onNewMessage
         .where((m) => m.conversationId == id)
         .listen(...)
```

## Notes

- `withAutomaticReconnect()` is enabled — the SDK will attempt to reconnect silently on transient network failures.
- The `_controller` is a **broadcast** stream so multiple screens (e.g. `ChatTab` and `HomeScreen`) can listen simultaneously without conflict.
- Date parsing uses `DateTime.tryParse` with a `DateTime.now()` fallback to avoid crashes on malformed server timestamps.

## Dependencies

- [[../constants/api_constants]] — `ApiConstants.baseUrl`
- [[../../features/chat/domain/chat_message]] — `ChatMessage`
- Wired up as a Riverpod singleton by [[signal_r_provider]]
