---
title: group_manage_screen.dart
type: file
dart_path: lib/features/home/presentation/screens/group_manage_screen.dart
---

# group_manage_screen.dart

## Purpose

Screen for managing the members of a group conversation. Shows the current member list with role badges, allows admins/moderators to change roles and remove members, and provides a search-and-chip bulk-add UI for adding new members.

## Key Class

**`GroupManageScreen`** — `ConsumerStatefulWidget`

| Param | Type | Description |
|-------|------|-------------|
| `groupId` | `String` | The MongoDB group ID |
| `groupName` | `String` | Shown in the AppBar subtitle |

## State (`_GroupManageScreenState`)

| Field | Type | Purpose |
|-------|------|---------|
| `_bulkController` | `TextEditingController` | Search input in `_BulkAddCard` |
| `_selectedRole` | `GroupRole` | Role to assign to new members (defaults to `member`) |
| `_isAdding` | `bool` | Disables the Add button during the API call |
| `_searchResults` | `List<Friend>` | Live search suggestions from `searchUsers()` |
| `_searchLoading` | `bool` | Spinner state for the search field |
| `_selectedUsers` | `List<Friend>` | Users staged as chips before the bulk-add is confirmed |

## Key Methods

### `_searchUsers(String q)`
Called on every keystroke in the search field:
1. Clears `_searchResults` if `q` is empty.
2. Calls `client.searchUsers(q.trim())`.
3. Filters out already-selected users from results.
4. Silently resets on error.

### `_bulkAdd()`
1. Captures `count = _selectedUsers.length` before clearing (avoids showing "0").
2. Calls `client.bulkAddMembers(groupId, userIds, role: _selectedRole)`.
3. Clears `_selectedUsers`, `_searchResults`, and the text controller.
4. Invalidates both `groupMembersProvider` and `conversationListProvider`.
5. Shows "Added N member(s)" snackbar on success, error snackbar on failure.

### `_changeRole(member, newRole)`
Calls `client.updateMemberRole(groupId, userId, newRole)` then invalidates `groupMembersProvider`.

### `_removeMember(member)`
Shows `_ConfirmRemoveDialog`. If confirmed, calls `client.removeMember(groupId, userId)` then invalidates both providers.

### `_canManage(members)`
Reads current userId from `authStateProvider`, finds themselves in the member list, and returns true if role is admin or moderator. Controls whether role-change and remove actions are shown.

## `_BulkAddCard` Widget

A `StatelessWidget` card receiving all state as props:

| Prop | Type | Purpose |
|------|------|---------|
| `controller` | `TextEditingController` | Search field |
| `selectedRole` | `GroupRole` | Role selector value |
| `onRoleChanged` | `ValueChanged<GroupRole?>` | Updates `_selectedRole` |
| `onAdd` | `VoidCallback?` | Null when adding or no users selected |
| `isAdding` | `bool` | Shows spinner in button |
| `searchResults` | `List<Friend>` | Suggestion dropdown items |
| `selectedUsers` | `List<Friend>` | Chips shown above the search field |
| `searchLoading` | `bool` | Spinner in search field |
| `onSearch` | `ValueChanged<String>` | Bound to `TextField.onChanged` |
| `onSelectUser` | `ValueChanged<Friend>` | Adds chip, removes from results, clears field |
| `onRemoveUser` | `ValueChanged<Friend>` | Removes a chip |

Layout (top to bottom):
1. Card header (icon + title)
2. Selected user `Chip` row (shown when `selectedUsers.isNotEmpty`)
3. Search text field (`onChanged: onSearch`)
4. Suggestion dropdown (shown when `searchResults.isNotEmpty`)
5. Role selector — three animated toggle buttons (Member / Moderator / Admin)
6. Add Members button (gradient when active, disabled when `_selectedUsers` is empty or adding)

## Other Widgets

| Widget | Purpose |
|--------|---------|
| `_MemberCard` | Card: colour-coded initials avatar, `member.name` (display name), role badge with icon, `PopupMenuButton` for role change and remove (shown when `canManage`) |
| `_ConfirmRemoveDialog` | `Dialog` asking for remove confirmation with Cancel / Remove buttons |
| `_ErrorView` | Error state with retry button |

## Dependencies

- [[../../../../auth/presentation/providers/auth_provider]] — `authStateProvider`
- [[../../data/social_data_provider]] — `socialApiClientProvider`, `groupMembersProvider`, `conversationListProvider`
- [[../../domain/models/friend]] — `Friend`
- [[../../domain/models/group]] — `GroupMember`, `GroupRole`
