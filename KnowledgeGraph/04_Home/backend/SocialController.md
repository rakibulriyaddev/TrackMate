---
title: SocialController.cs
type: file
cs_path: TrackMate.Api/Controllers/SocialController.cs
---

# SocialController.cs

## Purpose

All social operations: user search, DM creation, conversation list, location updates, and group CRUD + member management.

## Route

`api/social` (`[Route("api/[controller]")]`)

## Endpoints

### User Search

| Method | Route | Auth | Description |
|--------|-------|------|-------------|
| `GET` | `users/search?q=` | `[Authorize]` | Prefix search on username. Excludes caller. |

Searches `AuthModel` where `Type == UsernamePassword` and `Identifier.Contains(q, OrdinalIgnoreCase)`. Joins with `AccountModel` to return `FriendDto` (id, name, fullName, photoUrl).

---

### Conversations

| Method | Route | Auth | Description |
|--------|-------|------|-------------|
| `POST` | `conversations/dm` | `[Authorize]` | Get or create a DM conversation |
| `GET` | `conversations` | *(no [Authorize])* | Caller's conversation list |

**`POST conversations/dm`**
- Sorts `[callerId, targetUserId]` lexicographically and hashes: `$"dm/{ids[0]}/{ids[1]}".ChecksumId()` → deterministic conversation ID.
- If conversation already exists: returns the caller's existing `UserConversation`.
- If new: creates `Conversation` + two `UserConversation` records (each user's title = the other's username).

**`GET conversations`**
- Reads `TellMe.UserId` (no `[Authorize]` attribute, but uses the ambient context — fails with `401` if unauthenticated since `UserId` will be null).
- Returns all non-deleted `UserConversation` records for the caller.
- `UnreadCount = Conversation.MessageCnt - UserConversation.LastReadMessageOrder`.
- `LastReadMessageOrder` is now included in the response so the client can scroll to the first unread message.
- Sorted by `UpdatedAt` descending.

---

### Location

| Method | Route | Auth | Description |
|--------|-------|------|-------------|
| `PUT` | `location` | `[Authorize]` | Upsert caller's location |

Saves a `UserLocation` with `Id = userId` (upsert — overwrites previous location).

---

### Groups

| Method | Route | Auth | Description |
|--------|-------|------|-------------|
| `GET` | `groups` | `[Authorize]` | All groups the caller belongs to (with locations + resolved names) |
| `GET` | `groups/{id}` | `[Authorize]` | Single group with member locations + resolved names |
| `POST` | `groups` | `[Authorize]` | Create a group; caller becomes Admin |
| `GET` | `groups/{id}/members` | None | Member list with resolved names (no locations) |
| `POST` | `groups/{id}/members` | None | Bulk-add members; skips duplicates |
| `PUT` | `groups/{id}/members/{userId}` | None | Update a member's role |
| `DELETE` | `groups/{id}/members/{userId}` | None | Remove a member |

**Create group** side effects:
- Creates a `Conversation` with `Id = group.Id`.
- Creates a `UserConversation` per member (IsGroup=true, Title=group name).
- Sets `Conversation.MessageCnt = 1`, `LastMessagePreview = "You created this group."`, and saves a system `MessageModel` (`SenderId = "system"`, `Order = 1`).

**Bulk add** side effects:
- For each new member, creates a `UserConversation` so the group appears in their list.
- Fetches `AuthModel.Identifier` (username) for newly added users and composes a preview:
  - 1 user → `"{Name} added."`
  - 2 users → `"{A} and {B} added."`
  - 3+ users → `"{A}, {B} and {N-2} others added."`
- Increments `Conversation.MessageCnt`, sets `LastMessagePreview` to the preview string, and saves a system `MessageModel`. Visible to all existing group members since `LastMessagePreview` is on the shared `Conversation` document.

## Private Helpers

- `ToGroupDto(GroupModel, locationMap?, nameMap?)` — maps group + optional location and name dictionaries → `GroupDto`. When `nameMap` is provided, `GroupMemberDto.Name` is populated with the resolved display name.
- `GetLocationMapAsync(userIds)` — loads all `UserLocation` records and returns a `Dictionary<string, UserLocation>` filtered to the given userIds.
- `GetNameMapAsync(userIds)` — resolves display names: prefers `AccountModel.FullName`, falls back to `AuthModel.Identifier` (username), then raw userId.
- `ToUserConversationDto(UserConversation, Conversation)` — maps the combined data → `UserConversationDto`, including the new `LastReadMessageOrder` field.

## Dependencies

- [[../../TrackMate.Application/Interfaces/IDatabaseContext]]
- [[../../TrackMate.Domain/Context/TellMe]]
- [[../../TrackMate.Domain/Models/AccountModel]] — `AuthModel`, `AccountModel`, `AuthType`
- [[../../TrackMate.Domain/Models/GroupModel]] — `GroupModel`, `GroupMember`, `GroupMemberRole`
- [[../../TrackMate.Domain/Models/MessageModel]] — `Conversation`, `UserConversation`
- [[../../TrackMate.Domain/Models/UserLocation]] — `UserLocation`
- [[../../TrackMate.Domain/DTOs/GroupDto]], [[../../TrackMate.Domain/DTOs/FriendDto]], [[../../TrackMate.Domain/DTOs/UserConversationDto]]
- [[../../TrackMate.Domain/Extensions/ChecksumExtension]] — `ChecksumId()`
