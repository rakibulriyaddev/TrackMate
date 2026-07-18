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
| `GET` | `groups/{id}/members` | `[Authorize]` | Member list with resolved names (no locations) |
| `POST` | `groups/{id}/members` | `[Authorize]`, caller must be a group member | Bulk-add members; skips duplicates; always adds as `Member` regardless of what the request asks for |
| `PUT` | `groups/{id}/members/{userId}` | `[Authorize]`, caller must be group Admin | Update a member's role |
| `DELETE` | `groups/{id}/members/{userId}` | `[Authorize]`, caller must be group Admin | Remove a member |

**Create group** side effects:
- Creates a `Conversation` with `Id = group.Id`.
- Creates a `UserConversation` per member (IsGroup=true, Title=group name).
- Sets `Conversation.MessageCnt = 1`, `LastMessagePreview = "You created this group."`, and saves a system `MessageModel` (`SenderId = "system"`, `Order = 1`).

**Bulk add** — server-side rules, mirrored (but not solely relied on) by the Flutter UI:
- Caller must already be a member of the group (`Forbid()` otherwise) — any member can add people, not just admins.
- New members are always added with `Role = GroupMemberRole.Member`; the request's `Role` field is ignored (defense in depth — the client no longer sends anything else, but the API doesn't trust it either).
- For each new member, creates a `UserConversation` so the group appears in their list.
- Fetches `AuthModel.Identifier` (username) for newly added users and composes a preview:
  - 1 user → `"{Name} added."`
  - 2 users → `"{A} and {B} added."`
  - 3+ users → `"{A}, {B} and {N-2} others added."`
- Increments `Conversation.MessageCnt`, sets `LastMessagePreview` to the preview string, and saves a system `MessageModel`. Visible to all existing group members since `LastMessagePreview` is on the shared `Conversation` document.

**Update role / Remove member** — both endpoints share the same admin-and-invariant guard:
- Caller must be a group `Admin` (`IsAdmin(group, callerId)` helper) — `Forbid()` otherwise.
- Caller can't target themselves (`userId == callerId` → `BadRequest`) — an admin can't demote or remove their own membership through this API.
- The last remaining `Admin` can't be demoted to `Member` or removed (`BadRequest("A group must have at least one admin.")`) — checked via `group.Members.Count(m => m.Role == Admin) <= 1`. Combined with the self-target block, this invariant actually can't be violated in normal use (the acting admin always remains admin), but the explicit count check guards it directly too.

## Private Helpers

- `ToGroupDto(GroupModel, locationMap?, nameMap?)` — maps group + optional location and name dictionaries → `GroupDto`. When `nameMap` is provided, `GroupMemberDto.Name` is populated with the resolved display name.
- `GetLocationMapAsync(userIds)` — loads all `UserLocation` records and returns a `Dictionary<string, UserLocation>` filtered to the given userIds.
- `GetNameMapAsync(userIds)` — resolves display names: prefers `AccountModel.FullName`, falls back to `AuthModel.Identifier` (username), then raw userId.
- `ToUserConversationDto(UserConversation, Conversation)` — maps the combined data → `UserConversationDto`, including the new `LastReadMessageOrder` field.
- `IsAdmin(GroupModel, string? userId)` — true if `userId` is non-empty and belongs to a member with `Role == GroupMemberRole.Admin`. Used to gate `UpdateMemberRole` and `RemoveMember`.

## Dependencies

- [[../../TrackMate.Application/Interfaces/IDatabaseContext]]
- [[../../TrackMate.Domain/Context/TellMe]]
- [[../../TrackMate.Domain/Models/AccountModel]] — `AuthModel`, `AccountModel`, `AuthType`
- [[../../TrackMate.Domain/Models/GroupModel]] — `GroupModel`, `GroupMember`, `GroupMemberRole`
- [[../../TrackMate.Domain/Models/MessageModel]] — `Conversation`, `UserConversation`
- [[../../TrackMate.Domain/Models/UserLocation]] — `UserLocation`
- [[../../TrackMate.Domain/DTOs/GroupDto]], [[../../TrackMate.Domain/DTOs/FriendDto]], [[../../TrackMate.Domain/DTOs/UserConversationDto]]
- [[../../TrackMate.Domain/Extensions/ChecksumExtension]] — `ChecksumId()`
