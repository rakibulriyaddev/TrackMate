---
title: chat_messages_provider.dart
type: file
dart_path: lib/features/chat/data/chat_messages_provider.dart
---

# chat_messages_provider.dart

## Purpose

Riverpod provider declarations for the chat feature. Wires `ChatApiClient` to the shared auth Dio and exposes `messagesProvider` — an `AsyncNotifier` that loads messages on first watch and accepts real-time appends pushed from SignalR without re-fetching.

## Providers

| Provider | Type | Description |
|----------|------|-------------|
| `chatApiClientProvider` | `Provider<ChatApiClient>` | Creates `ChatApiClient` using `authApiClientProvider.dio` — inherits auth header + refresh interceptor |
| `messagesProvider` | `AsyncNotifierProvider.autoDispose.family<MessagesNotifier, List<ChatMessage>, String>` | Keyed by `conversationId`. Fetches the full message list on first watch. Auto-disposed when no screen is watching. |

## Key Class

**`MessagesNotifier`** — `AutoDisposeFamilyAsyncNotifier<List<ChatMessage>, String>`

| Method | Description |
|--------|-------------|
| `build(conversationId)` | Calls `ChatApiClient.getMessages(conversationId)` — initial HTTP fetch |
| `append(ChatMessage message)` | Adds a single real-time message to the current state without re-fetching. Guards against duplicates by checking `m.id`. Called by `ChatTab` when SignalR delivers a `NewMessage` event. |

## Data Flow / Sequence

```
ChatTab.initState
    └─ signalRService.onNewMessage
         .where(m.conversationId == id)
         .listen(m → messagesProvider(id).notifier.append(m))

ChatTab.build
    └─ ref.watch(messagesProvider(conversationId))
         ├─ loading → spinner
         └─ data    → ListView

_sendMessage / pull-to-refresh
    └─ ref.invalidate(messagesProvider(id))  ← triggers fresh HTTP fetch
```

## Notes

- Switching from `FutureProvider` to `AsyncNotifierProvider` enables the `append()` method — real-time messages are inserted directly into state without discarding the existing list.
- `.autoDispose` ensures stale message state is cleared when the user navigates away from a conversation.

## Dependencies

- [[../../auth/presentation/providers/auth_provider]] — `authApiClientProvider`
- [[chat_api_client]] — `ChatApiClient`
- [[../domain/chat_message]] — `ChatMessage`
- [[../../../core/providers/signal_r_provider]] — `signalRServiceProvider` (consumer, not imported here)
