---
title: MessageModel.cs
type: file
cs_path: TrackMate.Domain/Models/MessageModel.cs
---

# MessageModel.cs

## Purpose

Defines the individual message document stored in the `messagemodel` MongoDB collection. Each message belongs to a conversation and carries a monotonically increasing `Order` counter used for pagination and unread counting.

## Key Classes / Functions

- **`MessageModel : RepositoryItem`** — one chat message

## `MessageModel` — MongoDB collection: `messagemodel`

| Field | Type | Description |
|-------|------|-------------|
| `ConversationId` | `string` | Parent conversation |
| `SenderId` | `string` | Author's `AccountModel.Id` |
| `Type` | `MessageType` | Content type (Text, Image, …) |
| `Order` | `int` | Monotonic counter within the conversation |
| `TextContent` | `string?` | Plain text body (null for media messages) |
| `ReplyToMessageId` | `string?` | Optional reference to a quoted message |
| `ReplyToMessageContent` | `string?` | Denormalised preview of quoted message |
| `IsDeleted` | `bool` | Soft-delete flag |
| `SentAt` | `DateTime` | UTC send time |

**ID**: MD5 of `"{ConversationId}/{Order}"` via `ChecksumId()` — prevents duplicate inserts on retry.

## Dependencies

- [[RepositoryItem]] — base class
- [[MessageType]] — discriminates the content type (split into its own file)
- [[Conversation]] — the parent document whose `MessageCnt` counter drives `Order`
- [[ChecksumExtension]] — `ChecksumId()` used in `GetId()`

## Notes

`Order` is obtained from an atomic increment on the `Conversation.MessageCnt` field before inserting. Unread count for a user = `Conversation.MessageCnt - UserConversation.LastReadMessageOrder`.
