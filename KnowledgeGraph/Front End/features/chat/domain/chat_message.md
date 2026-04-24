---
title: chat_message.dart
type: file
dart_path: lib/features/chat/domain/chat_message.dart
---

# chat_message.dart

## Purpose

Immutable value object representing a single chat message as returned by the API.

## Key Class

**`ChatMessage`** — `const` constructor, all fields final.

## Fields

| Field | Type | Description |
|-------|------|-------------|
| `id` | `String` | Message ID (MD5 of `conversationId/order`) |
| `conversationId` | `String` | Which conversation this message belongs to |
| `senderId` | `String` | User ID of the sender |
| `order` | `int` | Sequential position within the conversation — used for sorting and unread count calculation |
| `text` | `String?` | Message content (null for non-text message types, not yet used) |
| `sentAt` | `DateTime` | Server-assigned send timestamp |

## Notes

`order` is the critical field — it's a monotonically incrementing counter per conversation. The unread count is computed as `Conversation.MessageCnt - UserConversation.LastReadMessageOrder`.

## Dependencies

- Created by [[../data/chat_api_client]]
- Consumed by [[../presentation/screens/tabs/chat_tab]]
