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

### Own Profile

| Method | Route | Auth | Description |
|--------|-------|------|-------------|
| `GET` | `me` | `[Authorize]` | Caller's own account as a `FriendDto` (name + photo) |

Used by the client (`myProfileProvider`) to get the caller's own avatar for chat — the caller isn't returned by `users/search` (self-excluded) and isn't a member of a DM's synthetic member list the way group members are, so this is the only way the client learns its own `PhotoUrl`.

---

### User Search

| Method | Route | Auth | Description |
|--------|-------|------|-------------|
| `GET` | `users/search?q=` | `[Authorize]` | Search by display name (or legacy username). Excludes caller. |

Matches against `AccountModel.FullName` (case-insensitive `Contains`) for every account, falling back to `AuthModel.Identifier` for legacy `UsernamePassword` accounts. **Important:** this app's only real sign-in path is Google OAuth (`AuthType.OAuthGoogle`) — no `UsernamePassword` accounts are ever created through the API, so the old "search by `AuthModel.Identifier` where `Type == UsernamePassword`" implementation matched zero real users. Fixed to search `AccountModel.FullName` instead, which is populated for every OAuth account. Returns `FriendDto` (id, name, fullName, photoUrl) per match.

---

### Nearby Users

| Method | Route | Auth | Description |
|--------|-------|------|-------------|
| `GET` | `users/nearby` | `[Authorize]` | Top 10 closest users by straight-line distance |

Proximity-based discovery for [[../../frontend/add_conversation_screen\|add_conversation_screen]]'s nearby-users banner — distinct from `users/search`, which requires knowing a username. No relationship/consent check: any user with a fresh location shows up in any other user's nearby list — flagged as an open gap during this feature's development, not yet resolved.

**`GetNearbyUsers`**
- Reads the caller's own `UserLocation` (by `Id = callerId`); if none on file yet, returns `Ok([])` immediately — nothing to compute distance against.
- Loads every `UserLocation`, filters out: the caller, anything last updated more than **15 minutes** ago (`staleBefore`), and anything farther than **50 km** (`MaxNearbyRadiusMeters`) — without the radius cap, a user with fewer than 10 people nearby would see someone hundreds of km away mislabeled "nearby".
- Computes `HaversineMeters(lat1, lon1, lat2, lon2)` (private static helper, standard formula, `EarthRadiusMeters = 6371000`) against the caller's position for each remaining location.
- Orders ascending by distance, takes 10, resolves names/photos via the existing `GetNameMapAsync`/`GetPhotoMapAsync` helpers (same pattern as `SearchUsers`), plus a direct `AccountModel.FullName` lookup for the DTO's `FullName` field.
- Returns `List<NearbyUserDto>` (see [[NearbyUserDto]]), closest first.

Client polls this every 30s while the add-conversation screen is open and location is on (see [[../frontend/add_conversation_screen|add_conversation_screen]]) — same cadence as the DM/map distance polling below, for a consistent freshness model across "how far away" features.

---

### Conversations

| Method | Route | Auth | Description |
|--------|-------|------|-------------|
| `POST` | `conversations/dm` | `[Authorize]` | Get or create a DM conversation |
| `GET` | `conversations` | *(no [Authorize])* | Caller's conversation list |
| `GET` | `conversations/{conversationId}/location` | `[Authorize]` | Caller's + DM peer's live locations |

**`POST conversations/dm`**
- Sorts `[callerId, targetUserId]` lexicographically and hashes: `$"dm/{ids[0]}/{ids[1]}".ChecksumId()` → deterministic conversation ID.
- Resolves both parties' display names via `GetNameMapAsync` (previously used a separate, more restrictive `AuthType.UsernamePassword`-only lookup that produced a raw userId as the title for any OAuth-only account — same underlying bug as the search endpoint, now consistently fixed).
- Looks up the target's `AccountModel.PhotoUrl` directly (by id) and threads it into the response `PhotoUrl` regardless of whether the conversation already existed or was just created.
- If conversation already exists: also looks up the target's existing `UserConversation` row (for its `LastReadMessageOrder`) and returns the caller's `UserConversation` via `ToUserConversationDto(callerUc, existing, targetPhotoUrl, existingTargetUc?.LastReadMessageOrder ?? 0)`.
- If new: creates `Conversation` + two `UserConversation` records (each user's title = the other's resolved display name), then returns via `ToUserConversationDto(..., targetUserConversation.LastReadMessageOrder)` — `0`, since the just-created row has nothing read yet.

**`GET conversations`**
- Reads `TellMe.UserId` (no `[Authorize]` attribute, but uses the ambient context — fails with `401` if unauthenticated since `UserId` will be null).
- Returns all non-deleted `UserConversation` records for the caller.
- `UnreadCount = Conversation.MessageCnt - UserConversation.LastReadMessageOrder`.
- `LastReadMessageOrder` is now included in the response so the client can scroll to the first unread message.
- For each non-group conversation, resolves the peer's *entire* `UserConversation` row by finding the *other* row sharing the same `ConversationId` (no `OtherUserId` field needed on the model — this reverse lookup works even for conversations created before this endpoint existed) — kept as the full row now (not just the `UserId`) so `LastReadMessageOrder` is available with no extra query. From it: `PhotoUrl` via `GetPhotoMapAsync`, `PeerLastLocationAt` via `GetLocationMapAsync` (peer's `UserLocation.LastUpdated`, or `null` if never shared), and `PeerLastReadMessageOrder` directly off the row — feeds the client's "seen" tick, see [[UserConversationDto]]. Group conversations get all three `null` (no group-avatar/presence/per-member-read feature).
- Sorted by `UpdatedAt` descending.
- `PeerLastLocationAt` lets the client show a green/gray "active" dot on the DM's avatar in the conversation list ([[../frontend/home_screen|home_screen.dart]]'s `_ConversationTile`) without a separate location fetch per row — same "pulled within the last minute" freshness rule used everywhere else (`GetGroup`'s member locations, `GetDmLocation`).

**`GET conversations/{conversationId}/location`**
- DM-only counterpart to the group `GetGroup`/`GetGroupMembers` location data — the map tab was previously hard-disabled for DMs because there was no `GroupModel` backing a 1:1 conversation, and thus no member/location list to poll.
- Verifies the caller has a non-group `UserConversation` for this `conversationId` (`404` otherwise), then finds the peer via the same reverse-lookup trick used in `GetConversations`.
- Returns `[caller, peer]` as a 2-entry `List<GroupMemberDto>` (name, photo, location) — deliberately reuses `GroupMemberDto`'s shape so the Flutter client's existing group-map rendering code works unchanged for DMs (see [[../../../06_Map/frontend/map_tab|map_tab.dart]]).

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
| `GET` | `groups` | `[Authorize]` | All groups the caller belongs to (with locations, names, photos) |
| `GET` | `groups/{id}` | `[Authorize]` | Single group with member locations, names, photos |
| `POST` | `groups` | `[Authorize]` | Create a group; caller becomes Admin |
| `GET` | `groups/{id}/members` | `[Authorize]` | Member list with resolved names + photos (no locations) |
| `POST` | `groups/{id}/members` | `[Authorize]`, caller must be a group member | Bulk-add members; skips duplicates; always adds as `Member` regardless of what the request asks for |
| `PUT` | `groups/{id}/members/{userId}` | `[Authorize]`, caller must be group Admin | Update a member's role |
| `DELETE` | `groups/{id}/members/{userId}` | `[Authorize]`, caller must be group Admin | Remove a member |

**Create group** side effects:
- Creates a `Conversation` with `Id = group.Id`.
- Creates a `UserConversation` per member (IsGroup=true, Title=group name).
- Sets `Conversation.MessageCnt = 1`, `LastMessagePreview = "You created this group."`, and saves a system `MessageModel` (`SenderId = "system"`, `Order = 1`).
- Broadcasts that system message live via `_hubContext.Clients.Groups(group.Members.Select(m => m.UserId).ToList()).SendAsync("NewMessage", dto)` — targets every member's personal [[../../05_Conversation/backend/ChatHub|ChatHub]] channel directly (member list is already in scope, no extra DB query needed) — same `MessageDto` shape and same hub event as [[../../05_Conversation/backend/ChatController|ChatController]]'s real `SendMessage`, so the client's existing `SignalRService.onNewMessage` listener picks it up unchanged (see **System Message Broadcasting** below).

**Bulk add** — server-side rules, mirrored (but not solely relied on) by the Flutter UI:
- Caller must already be a member of the group (`Forbid()` otherwise) — any member can add people, not just admins.
- New members are always added with `Role = GroupMemberRole.Member`; the request's `Role` field is ignored (defense in depth — the client no longer sends anything else, but the API doesn't trust it either).
- For each new member, creates a `UserConversation` so the group appears in their list.
- Resolves display names for newly added users via `GetNameMapAsync` (previously a restrictive `AuthType.UsernamePassword`-only lookup, same bug/fix as above) and composes a preview:
  - 1 user → `"{Name} added."`
  - 2 users → `"{A} and {B} added."`
  - 3+ users → `"{A}, {B} and {N-2} others added."`
- Increments `Conversation.MessageCnt`, sets `LastMessagePreview` to the preview string, and saves a system `MessageModel`. Visible to all existing group members since `LastMessagePreview` is on the shared `Conversation` document.
- Broadcasts that system message live via the same `_hubContext.Clients.Groups(group.Members.Select(m => m.UserId).ToList()).SendAsync("NewMessage", dto)` pattern as group creation (see **System Message Broadcasting** below).

## System Message Broadcasting

Both group-creation and bulk-add-members system messages (`SenderId = "system"`) are pushed live over SignalR immediately after `SaveItemAsync`, not just written to the DB. Previously these two spots only persisted the `MessageModel` — a member already inside the conversation's Chat tab wouldn't see "X added." or "You created this group." appear until they left and reopened the conversation (which triggers a full `GetMessages` refetch). Fixed by injecting `IHubContext<ChatHub>` into `SocialController` (same hub as `ChatController`) and sending a `MessageDto` shaped identically to the one `ChatController.SendMessage` broadcasts, over the `"NewMessage"` event.

Broadcast target was originally `Clients.Group(conversationId)` (back when [[../../05_Conversation/backend/ChatHub|ChatHub]] grouped connections per-conversation). Now that the hub groups connections by `UserId` instead, both call sites target `Clients.Groups(group.Members.Select(m => m.UserId).ToList())` — the group's member roster is already loaded in both handlers, so no extra query is needed here (contrast with `ChatController.SendMessage`, which has to look up `UserConversation` rows since it only has a bare `conversationId`). The Flutter client's `SignalRService.on('NewMessage', ...)` handler already treats `senderId == 'system'` as `isSystem: true` — no client-side change was needed.

**Update role / Remove member** — both endpoints share the same admin-and-invariant guard:
- Caller must be a group `Admin` (`IsAdmin(group, callerId)` helper) — `Forbid()` otherwise.
- Caller can't target themselves (`userId == callerId` → `BadRequest`) — an admin can't demote or remove their own membership through this API.
- The last remaining `Admin` can't be demoted to `Member` or removed (`BadRequest("A group must have at least one admin.")`) — checked via `group.Members.Count(m => m.Role == Admin) <= 1`. Combined with the self-target block, this invariant actually can't be violated in normal use (the acting admin always remains admin), but the explicit count check guards it directly too.

## Private Helpers

- `HaversineMeters(lat1, lon1, lat2, lon2)` — straight-line distance in meters between two coordinates. Used only by `GetNearbyUsers`; the Flutter client has its own equivalent, [[../../_Shared/frontend/geo_utils|geo_utils.dart]]'s `GeoUtils.haversineMeters`, for the map tab and DM-distance features — no code sharing across the client/server boundary, just the same formula on both sides.
- `ToGroupDto(GroupModel, locationMap?, nameMap?, photoMap?)` — maps group + optional location/name/photo dictionaries → `GroupDto`. When `nameMap`/`photoMap` are provided, `GroupMemberDto.Name`/`PhotoUrl` are populated.
- `GetLocationMapAsync(userIds)` — loads all `UserLocation` records and returns a `Dictionary<string, UserLocation>` filtered to the given userIds.
- `GetNameMapAsync(userIds)` — resolves display names: prefers `AccountModel.FullName`, falls back to `AuthModel.Identifier` (username), then raw userId.
- `GetPhotoMapAsync(userIds)` — resolves `AccountModel.PhotoUrl` per userId, normalizing empty string to `null`. Used everywhere a `PhotoUrl` needs to be attached (conversations, DM location, group member endpoints).
- `ToUserConversationDto(UserConversation, Conversation, photoUrl?, peerLastReadMessageOrder?)` — maps the combined data → `UserConversationDto`, including `LastReadMessageOrder`, `PhotoUrl`, and `PeerLastReadMessageOrder` (force-nulled when `uc.IsGroup`, regardless of what's passed in).
- `IsAdmin(GroupModel, string? userId)` — true if `userId` is non-empty and belongs to a member with `Role == GroupMemberRole.Admin`. Used to gate `UpdateMemberRole` and `RemoveMember`.

## Dependencies

- [[../../TrackMate.Application/Interfaces/IDatabaseContext]]
- `IHubContext<ChatHub>` — used only to broadcast system messages live (see **System Message Broadcasting**); same hub [[../../05_Conversation/backend/ChatController|ChatController]] uses for real messages
- [[../../TrackMate.Domain/Context/TellMe]]
- [[../../TrackMate.Domain/Models/AccountModel]] — `AuthModel`, `AccountModel`, `AuthType`
- [[../../TrackMate.Domain/Models/GroupModel]] — `GroupModel`, `GroupMember`, `GroupMemberRole`
- [[../../TrackMate.Domain/Models/MessageModel]] — `Conversation`, `UserConversation`
- [[../../TrackMate.Domain/Models/UserLocation]] — `UserLocation`
- [[../../TrackMate.Domain/DTOs/GroupDto]], [[../../TrackMate.Domain/DTOs/FriendDto]], [[../../TrackMate.Domain/DTOs/UserConversationDto]], [[NearbyUserDto]]
- [[../../TrackMate.Domain/Extensions/ChecksumExtension]] — `ChecksumId()`
