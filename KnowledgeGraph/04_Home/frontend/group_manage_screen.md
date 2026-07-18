---
title: group_manage_screen.dart
type: file
dart_path: lib/features/home/presentation/screens/group_manage_screen.dart
---

# group_manage_screen.dart

## Purpose

Screen for managing the members of a group conversation. Shows the current member list with role badges and a `(You)` tag on the caller's own row. Any member can add people (via a FAB + bottom sheet); only admins can change roles or remove members, and never on their own row.

## Key Class

**`GroupManageScreen`** — `ConsumerStatefulWidget`

| Param | Type | Description |
|-------|------|-------------|
| `groupId` | `String` | The MongoDB group ID |
| `groupName` | `String` | Shown in the AppBar subtitle |

## State (`_GroupManageScreenState`)

The old inline bulk-add card and its search/selection state are gone — that UI now lives entirely in `_AddMembersSheet` (see below). `_GroupManageScreenState` only holds the screen's own action methods; no add-flow state.

## Key Methods

### `_openAddMembersSheet()`
Triggered by the FAB. Reads the already-loaded `groupMembersProvider(groupId)` value synchronously (`ref.read(...).valueOrNull`) to build `existingMemberIds`, then opens `_AddMembersSheet` via `showModalBottomSheet<int>` (transparent barrier, `isScrollControlled: true` so it can grow with the keyboard). The sheet pops with the added count; on success this method invalidates `groupMembersProvider` + `conversationListProvider` and shows an "Added N member(s)" snackbar.

### `_changeRole(member, newRole)`
Calls `client.updateMemberRole(groupId, userId, newRole)` then invalidates `groupMembersProvider`.

### `_removeMember(member)`
Shows `_ConfirmRemoveDialog` (dialog body now reads `member.name`, not the raw userId). If confirmed, calls `client.removeMember(groupId, userId)` then invalidates both providers.

### `_canManage(members)`
Reads current userId from `authStateProvider`, finds themselves in the member list, and returns true only if their role is `admin` (moderator no longer exists as a role). Gates whether the per-row `PopupMenuButton` renders at all.

In `build()`, `currentUserId` is also read directly (from `authStateProvider`) so each `_MemberCard` can be passed `isSelf: member.userId == currentUserId` — this drives the `(You)` tag and, combined with `canManage`, whether the popup menu shows on that row.

## `_AddMembersSheet` / `_AddMembersSheetState`

`ConsumerStatefulWidget` shown as a modal bottom sheet from the FAB. Owns its own search/selection state (previously lived on the screen itself):

| Field | Type | Purpose |
|-------|------|---------|
| `groupId` | `String` (widget param) | Passed through to `bulkAddMembers` |
| `existingMemberIds` | `Set<String>` (widget param) | Current group members' userIds — search results are filtered against this so people already in the group never show up as addable |
| `_searchResults` | `List<Friend>` | Live suggestions from `searchUsers()`, filtered against both `_selectedUsers` and `existingMemberIds` |
| `_selectedUsers` | `List<Friend>` | Staged as chips before confirming |
| `_isAdding` | `bool` | Disables the button mid-request |

Search-suggestion tiles and selected-user chips both render `user.photoUrl` (via `Image.network`/`CircleAvatar.backgroundImage`) with an initials fallback, same pattern as `_MemberCard` below.

**`_addToGroup()`** calls `client.bulkAddMembers(groupId, userIds, role: GroupRole.member)` — always `member`, there is no role picker in this UI anymore (the backend also enforces this server-side; see [[../../../../../../Api/TrackMate.Api/Controllers/SocialController|SocialController]]). Pops the sheet with the added count on success.

Layout (top to bottom): drag handle → "Add members" title + "Everyone added joins as Member..." hint → selected-user chips → search field → suggestion list → "Add N to group" button (gradient when `_selectedUsers` is non-empty).

## Other Widgets

| Widget | Purpose |
|--------|---------|
| `_MemberCard` | Card: `member.photoUrl` via `Image.network`, falling back to a colour-coded initials avatar (from `member.name`) when null or on load error, name + `(You)` tag when `isSelf`, role badge with icon, `PopupMenuButton` for role change and remove — only rendered when `canManage && !isSelf` |
| `_ConfirmRemoveDialog` | `Dialog` asking for remove confirmation ("Remove {name} from this group?") with Cancel / Remove buttons |
| `_ErrorView` | Error state with retry button |

**`_MemberCard` popup menu contents** are role-dependent, not a fixed three-item list: a `member` row shows *Make Admin* + *Remove*; an `admin` row shows *Make Member* + *Remove*. There's no scenario to show both "make admin" and "make member" on the same row since a member only ever has one current role.

## Dependencies

- [[../../../../auth/presentation/providers/auth_provider]] — `authStateProvider`
- [[../../data/social_data_provider]] — `socialApiClientProvider`, `groupMembersProvider`, `conversationListProvider`
- [[../../domain/models/friend]] — `Friend`
- [[../../domain/models/group]] — `GroupMember`, `GroupRole`
