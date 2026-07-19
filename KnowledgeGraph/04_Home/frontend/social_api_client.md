---
title: social_api_client.dart
type: file
dart_path: lib/features/home/data/social_api_client.dart
---

# social_api_client.dart

## Purpose

Dio-based HTTP client for all social operations: conversations, groups, member management, user search, and location updates. Receives the shared authenticated `Dio` from `authApiClientProvider` so auth headers and 401 refresh are handled automatically.

## Key Class

**`SocialApiClient`**

```dart
SocialApiClient(this._dio)
```

### Methods

| Method | HTTP | Endpoint | Returns | Description |
|--------|------|----------|---------|-------------|
| `getMe()` | GET | `/api/social/me` | `Friend?` | Caller's own name + photo; `silent` |
| `getConversations()` | GET | `/api/social/conversations` | `List<Conversation>` | All conversations for the current user; `silent` |
| `getGroups()` | GET | `/api/social/groups` | `List<Group>` | All groups the user belongs to |
| `createGroup(name, memberUserIds?)` | POST | `/api/social/groups` | `Group` | Creates a group with optional initial members |
| `getGroupMembers(groupId)` | GET | `/api/social/groups/{id}/members` | `List<GroupMember>` | Members of a specific group; `silent` |
| `bulkAddMembers(groupId, userIds, role)` | POST | `/api/social/groups/{id}/members` | `Group` | Adds multiple members at once; `role` defaults to `GroupRole.member` |
| `updateMemberRole(groupId, userId, role)` | PUT | `/api/social/groups/{id}/members/{userId}` | `GroupMember` | Changes a single member's role |
| `removeMember(groupId, userId)` | DELETE | `/api/social/groups/{id}/members/{userId}` | `void` | Removes a member from the group |
| `searchUsers(q)` | GET | `/api/social/users/search?q={q}` | `List<Friend>` | Display-name search (see backend note — was previously username-only and matched nothing) |
| `getNearbyUsers()` | GET | `/api/social/users/nearby` | `List<NearbyUser>` | Top-10 closest users by straight-line distance; `silent` |
| `updateLocation(latitude, longitude, accuracy)` | PUT | `/api/social/location` | `void` | Updates the current user's location in the server |
| `getGroup(groupId)` | GET | `/api/social/groups/{id}` | `Group` | Fetches a single group with members and locations; `silent` |
| `startDm(targetUserId)` | POST | `/api/social/dm` | `Conversation` | Opens (or returns existing) DM with a user |
| `getDmLocation(conversationId)` | GET | `/api/social/conversations/{id}/location` | `List<GroupMember>` | `[me, peer]` with live locations for a DM; `silent` |

### Private Helpers

- `_parseGroup(Map)` — Maps raw JSON → `Group` with a list of `GroupMember` objects.
- `_parseMember(dynamic)` — Delegates to `GroupMember.fromJson(e)`.

## Notes

- `bulkAddMembers` sends `role` as its integer index (0 = member, 2 = admin) — though the caller ([[../presentation/screens/group_manage_screen|group_manage_screen]]'s `_AddMembersSheet`) always passes `GroupRole.member`, and the backend ignores this field anyway and forces `Member` server-side.
- `searchUsers`/`getMe` return `Friend` objects mapped inline; no dedicated parser method. `getNearbyUsers` similarly maps inline to `NearbyUser` (see [[nearby_user]]) rather than via a shared parser.
- `getDmLocation` deliberately reuses `_parseMember`/`GroupMember` (the same model groups use) rather than a DM-specific model — the backend's `GetDmLocation` endpoint returns the exact same JSON shape as `getGroupMembers`, so [[../../06_Map/frontend/map_tab|map_tab.dart]] can render a DM's 2-person "group" with zero special-casing.

## Dependencies

- [[../domain/models/conversation_item]] — `Conversation`
- [[../domain/models/friend]] — `Friend`
- [[../domain/models/nearby_user]] — `NearbyUser`
- [[../domain/models/group]] — `Group`, `GroupMember`, `GroupRole`
- [[../../../core/constants/api_constants]] — endpoint paths
- Wired up by [[social_data_provider]] using the Dio from [[../../auth/data/auth_api_client]]
