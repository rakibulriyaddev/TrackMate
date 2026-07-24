---
title: chat_api_client.dart
type: file
dart_path: lib/features/chat/data/chat_api_client.dart
---

# chat_api_client.dart

## Purpose

Dio-based HTTP client for chat message operations. Receives an already-authenticated `Dio` instance (from `authApiClientProvider`) so it inherits the `Authorization` header and 401 auto-refresh interceptor.

## Key Class

**`ChatApiClient`**

### Constructor

```dart
ChatApiClient(this._dio)
```

Takes the shared `Dio` from `AuthApiClient` — no authentication setup needed here.

### Methods

| Method | HTTP | Endpoint | Description |
|--------|------|----------|-------------|
| `getMessages(conversationId)` | GET | `/api/chat/{id}/messages` | Returns `List<ChatMessage>` sorted by `order`; marked `silent` — no error SnackBar |
| `sendMessage(conversationId, text, replyToMessageId)` | POST | `/api/chat/{id}/messages` | `replyToMessageId` optional — omitted from the request body entirely when null, rather than sent as `null`. Returns newly created `ChatMessage` |
| `markAsRead(conversationId)` | PUT | `/api/chat/{id}/read` | Sets `LastReadMessageOrder` server-side; marked `silent` |

### `_parseMessage(d)` — private

Maps raw `Map<String, dynamic>` → `ChatMessage`. Handles null-safety for all fields. Populates `senderName` from `d['senderName']`, falling back to `senderId` when absent. Sets `ChatMessage.isSystem = true` when `senderId == "system"` (used for group lifecycle events such as "You created this group." or "{Name} added."). Passes `d['replyToMessageId']`/`d['replyToMessageContent']` straight through as nullable strings.

### `_parseDate(v)` — private

Converts string ISO dates (or null) to `DateTime`. Falls back to `DateTime.now()`.

## Dependencies

- [[../domain/chat_message]] — `ChatMessage` entity
- [[../../../core/constants/api_constants]] — endpoint paths
- Wired up by [[chat_messages_provider]] using the Dio from [[../../auth/data/auth_api_client]]
