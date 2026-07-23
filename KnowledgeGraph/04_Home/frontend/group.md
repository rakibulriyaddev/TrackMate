---
title: group.dart
type: file
dart_path: lib/features/home/domain/models/group.dart
---

# group.dart

## Purpose

Domain models for groups and their members, including location data. Used by both the home feature (group management) and the chat feature (map tab).

## Classes

### `MemberLocation`

A member's last known GPS position.

| Field | Type | Description |
|-------|------|-------------|
| `latitude` | `double` | WGS-84 latitude |
| `longitude` | `double` | WGS-84 longitude |
| `updatedAt` | `DateTime?` | When the location was last uploaded |

**Computed:** `latLng` → `LatLng(latitude, longitude)` for use with `flutter_map`.

**`isRecent({Duration threshold})`** — returns true if `updatedAt` is within `threshold` (default: 5 minutes).

**Gotcha (fixed):** `fromJson`/`toJson` read/wrote the wire key as snake_case `updated_at`, but the backend's `LocationDto` (see [[../backend/LocationDto|LocationDto]]) serializes camelCase `updatedAt` — the default `System.Text.Json` policy used by every other field on this API (`peerLastLocationAt`, `photoUrl`, etc.). The mismatch meant `updatedAt` always parsed to `null`, so `isRecent()`/`isActive` were permanently `false` everywhere `MemberLocation` is used (map tab pins/chips, DM appbar dot, group members list) — while the home page's conversation list stayed correct because `Conversation.fromJson` already used the right camelCase key. Fixed by renaming both keys to `updatedAt`. Lesson: this API has no snake_case fields anywhere — any new DTO field parsed in Dart should use camelCase to match.

---

### `GroupRole`

```dart
enum GroupRole { member, admin }
```

Two roles only — `moderator` was removed. Indices (0, 1) don't need to match the API's numeric `Admin = 2` — `roleFromString` maps the wire value explicitly rather than relying on index parity. `GroupMember.roleFromString` parses both string names and numeric strings.

---

### `GroupMember`

| Field | Type | Description |
|-------|------|-------------|
| `userId` | `String` | The member's user ID |
| `name` | `String` | Resolved display name from the server (`AccountModel.FullName` or username). Falls back to `userId` when absent. Used in marker initials, bottom sheet labels, and manage screen tiles. |
| `photoUrl` | `String?` | Member's profile photo. Rendered (with an initials fallback) in [[group_manage_screen]]'s member card/add-people sheet and every avatar in [[../../../chat/presentation/screens/tabs/map_tab\|map_tab]] (marker, selected-member row, bottom chip scroller). |
| `role` | `GroupRole` | Their role in the group |
| `location` | `MemberLocation?` | Last known location; null if never shared |

**Computed properties:**

| Property | Returns | Description |
|----------|---------|-------------|
| `hasLocation` | `bool` | `location != null` |
| `roleLabel` | `String` | "Admin" / "Member" |
| `initials` | `String` | 1-2 uppercase chars derived from `name`. Splits on whitespace, `_`, or `-`; takes first char of first two segments. |
| `isActive` | `bool` | `location?.isRecent(threshold: 1 minute) ?? false` — true only if the location was pulled within the last minute; a present-but-stale location doesn't count. Drives the green/gray presence dot on every marker/avatar in [[../../../chat/presentation/screens/tabs/map_tab\|map_tab]] (`_UserMarker`, `_AvatarChip`) — shown whenever `hasLocation`, colored by `isActive`. |

**`copyWithLocation(MemberLocation?)`** — returns a new `GroupMember` with a replaced location (preserves `photoUrl`).

**`roleFromString(String?)`** — static parser: handles `"admin"`/`"2"`, defaults to `member` for anything else (including the old `"moderator"`/`"1"` values, should any linger in old data).

---

### `Group`

| Field | Type | Description |
|-------|------|-------------|
| `id` | `String` | MongoDB group ID |
| `name` | `String` | Group display name |
| `members` | `List<GroupMember>` | All members with roles and optional locations |
| `avatarUrl` | `String?` | Not currently used in UI |

**Computed:**
- `memberIds` → `List<String>` of userIds.
- `membersWithLocation` → filtered list of members where `hasLocation == true`.

**`applyLocations(Map<String, MemberLocation>)`** — returns a new `Group` with locations merged from the map, useful for merging a location poll response into existing group data.

## Dependencies

- `package:latlong2/latlong2.dart` — `LatLng` (used by `MemberLocation.latLng`)
- Consumed by [[../../../data/social_api_client]], [[../../../../../chat/presentation/screens/conversation_screen]], [[../../../../../chat/presentation/screens/tabs/map_tab]]
