---
title: UserConversation.cs
type: file
cs_path: TrackMate.Domain/Models/UserConversation.cs
---

# UserConversation.cs

## Purpose

Per-user inbox entry in the `userconversation` MongoDB collection. One document per (user, conversation) pair. Tracks the user's read position, mute/pin/archive preferences, and soft-delete state.

## Key Classes / Functions

- **`UserConversation : RepositoryItem`** — per-user conversation view

## `UserConversation` — MongoDB collection: `userconversation`

| Field | Type | Description |
|-------|------|-------------|
| `UserId` | `string` | Owning user |
| `ConversationId` | `string` | References `Conversation.Id` |
| `Title` | `string` | Display name (other user's name for DMs, group name for groups) |
| `IsGroup` | `bool` | Disambiguates DM vs group |
| `GroupId` | `string?` | Set for group conversations; null for DMs |
| `LastReadMessageOrder` | `int` | The highest `Order` the user has acknowledged |
| `LastReadAt` | `DateTime?` | When the user last read |
| `IsMuted` | `bool` | Suppress notifications |
| `IsPinned` | `bool` | Pinned to top of inbox |
| `IsArchived` | `bool` | Hidden from main inbox |
| `IsDeleted` | `bool` | Soft-delete (hides from all views) |
| `DeletedAt` | `DateTime?` | When soft-deleted |

**ID**: MD5 of `"{UserId}/{ConversationId}"` via `ChecksumId()`.

## Data Flow / Sequence

```
Unread count = Conversation.MessageCnt - UserConversation.LastReadMessageOrder
POST /mark-read → update LastReadMessageOrder + LastReadAt
```

## Dependencies

- [[RepositoryItem]] — base class
- [[Conversation]] — the shared conversation this entry points to
- [[ChecksumExtension]] — `ChecksumId()` used in `GetId()`

## Notes

`Title` is denormalised at creation time (DM start or group creation). If a user later changes their display name, existing `UserConversation.Title` values for DMs are not updated — a known limitation.
