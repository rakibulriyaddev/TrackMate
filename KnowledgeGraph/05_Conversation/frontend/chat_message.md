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
| `id` | `String` | Message ID |
| `conversationId` | `String` | Which conversation this message belongs to |
| `senderId` | `String` | User ID of the sender, or `"system"` for automated messages |
| `senderName` | `String` | Resolved display name from the server (`AccountModel.FullName` or username). Falls back to `senderId` when absent. Used in `ChatTab` sender labels and SignalR push payloads. |
| `order` | `int` | Sequential position within the conversation — used for sorting and unread count calculation |
| `text` | `String?` | Message content (null for non-text message types, not yet used) |
| `sentAt` | `DateTime` | Server-assigned send timestamp |
| `isSystem` | `bool` | `true` when `senderId == "system"` — set by `ChatApiClient._parseMessage` and `SignalRService` handler |
| `replyToMessageId` | `String?` | Id of the quoted message, if this message is a reply |
| `replyToMessageContent` | `String?` | Denormalised snippet of the quoted message's text, rendered inside the bubble in `chat_tab.dart` |

## Notes

`order` is the critical field — it's a monotonically incrementing counter per conversation. The unread count is computed as `Conversation.MessageCnt - UserConversation.LastReadMessageOrder`.

`isSystem` is set by `ChatApiClient._parseMessage` by checking whether `senderId == "system"`. System messages are posted automatically by the backend on group creation and member addition events.

## Dependencies

- Created by [[../data/chat_api_client]]
- Consumed by [[../presentation/screens/tabs/chat_tab]]
