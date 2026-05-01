---
title: RepositoryItem.cs
type: file
cs_path: TrackMate.Domain/Models/RepositoryItem.cs
---

# RepositoryItem.cs

## Purpose

Abstract base class for all MongoDB document models. Enforces a consistent `Id` field and forces subclasses to define their own ID generation logic.

## Class

**`RepositoryItem`** (abstract)

| Member | Type | Description |
|--------|------|-------------|
| `Id` | `string` | The MongoDB `_id` value |
| `GetItemId()` | `string` | Calls `GetId()`, assigns result to `Id`, throws if empty |
| `GetId()` | `abstract string` | Each subclass computes its own deterministic or assigned ID |

## Pattern

`MongoDbContext.SaveItemAsync` calls `item.GetItemId()` before upserting. This means the ID is always computed just before the save, preventing stale IDs if the object was constructed with a placeholder.

## Subclasses

- `AccountModel` — uses a pre-assigned `Guid.NewGuid()` string
- `AuthModel` — uses `AuthHelper.GetAuthId(Type, Identifier)`
- `Conversation` — uses a pre-assigned or computed ID
- `UserConversation` — `$"{UserId}/{ConversationId}".ChecksumId()`
- `MessageModel` — `$"{ConversationId}/{Order}".ChecksumId()`
- `GroupModel` — uses a pre-assigned `Guid.NewGuid("N")` string
- `RefreshTokenModel` — uses the raw token string as ID (for O(1) lookup)
- `UserLocation` — uses `userId` as ID (one location record per user)
