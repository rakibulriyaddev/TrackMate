---
title: chat_messages_provider.dart
type: file
dart_path: lib/features/chat/data/chat_messages_provider.dart
---

# chat_messages_provider.dart

## Purpose

Riverpod provider declarations for the chat feature. Wires `ChatApiClient` to the shared auth Dio and exposes `messagesProvider` for screens to consume.

## Providers

| Provider | Type | Description |
|----------|------|-------------|
| `chatApiClientProvider` | `Provider<ChatApiClient>` | Creates `ChatApiClient` using `authApiClientProvider.dio` — inherits auth header + refresh interceptor |
| `messagesProvider` | `FutureProvider.autoDispose.family<List<ChatMessage>, String>` | Fetches messages for a given `conversationId`. Auto-disposed when no screen is watching. Invalidated after send or on poll tick. |

## Notes

`messagesProvider` is `.autoDispose` so it cleans up when the conversation screen is closed — no stale data leaks between conversations.

## Dependencies

- [[../../auth/presentation/providers/auth_provider]] — `authApiClientProvider`
- [[chat_api_client]] — `ChatApiClient`
- [[../domain/chat_message]] — `ChatMessage`
