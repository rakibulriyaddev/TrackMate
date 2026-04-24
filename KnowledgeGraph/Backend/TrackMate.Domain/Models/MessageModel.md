---
title: MessageModel.cs
type: file
cs_path: TrackMate.Domain/Models/MessageModel.cs
---

# MessageModel.cs

## Purpose

Contains the three entities that make up the chat infrastructure: `Conversation`, `UserConversation`, and `MessageModel`, plus the `MessageType` enum.

## `MessageType` Enum

```csharp
enum MessageType { Text, Image, Video, Audio, Document, Location }
```

Only `Text` is used currently.

## `Conversation` — MongoDB collection: `conversation`

The shared conversation record — one per conversation (DM or group).

| Field | Type | Description |
|-------|------|-------------|
| `LastMessagePreview` | `string?` | Truncated (100 chars) preview of the last message |
| `MessageCnt` | `int` | Monotonically incrementing message counter. Also serves as the `Order` of the next message. |
| `UpdatedAt` | `DateTime` | Timestamp of the last activity |

**ID**: Pre-assigned or computed by caller (DM: `ChecksumId` of sorted user IDs; Group: same as `GroupModel.Id`).

## `UserConversation` — MongoDB collection: `userconversation`

Per-user view of a conversation — each participant has their own record.

| Field | Type | Description |
|-------|------|-------------|
| `UserId` | `string` | The user this record belongs to |
| `ConversationId` | `string` | The shared `Conversation.Id` |
| `Title` | `string` | Display name (DM: other user's username; Group: group name) |
| `IsGroup` | `bool` | Whether this is a group conversation |
| `GroupId` | `string?` | The `GroupModel.Id` (only when `IsGroup == true`) |
| `LastReadMessageOrder` | `int` | Highest `Order` the user has seen — drives unread count |
| `LastReadAt` | `DateTime?` | When `MarkAsRead` was last called |
| `IsMuted` | `bool` | Notification mute flag |
| `IsPinned` | `bool` | Pinned to top of list |
| `IsArchived` | `bool` | Archived flag |
| `IsDeleted` | `bool` | Soft-delete flag |

**ID**: `$"{UserId}/{ConversationId}".ChecksumId()`

**Unread count formula**: `Conversation.MessageCnt - UserConversation.LastReadMessageOrder`

## `MessageModel` — MongoDB collection: `messagemodel`

| Field | Type | Description |
|-------|------|-------------|
| `ConversationId` | `string` | Parent conversation |
| `SenderId` | `string` | Author's user ID |
| `Type` | `MessageType` | Message type (only `Text` used) |
| `Order` | `int` | Sequential position — value of `Conversation.MessageCnt` at send time |
| `TextContent` | `string?` | Message text |
| `ReplyToMessageId` | `string?` | ID of the replied-to message (not yet used by UI) |
| `ReplyToMessageContent` | `string?` | Cached reply preview (not yet used by UI) |
| `IsDeleted` | `bool` | Soft-delete flag |
| `SentAt` | `DateTime` | UTC timestamp |

**ID**: `$"{ConversationId}/{Order}".ChecksumId()` — deterministic, no two messages in the same conversation share an `Order`.

## Dependencies

- [[../Extensions/ChecksumExtension]] — `ChecksumId()` used in `GetId()` methods
