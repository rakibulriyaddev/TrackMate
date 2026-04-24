---
title: friend.dart
type: file
dart_path: lib/features/home/domain/models/friend.dart
---

# friend.dart

## Purpose

Value object representing a user returned by the username search API (`GET /api/social/users/search`). Used in `AddConversationScreen` and `GroupManageScreen`'s bulk-add flow.

## Key Class

**`Friend`** — `const` constructor, all fields final.

## Fields

| Field | Type | Description |
|-------|------|-------------|
| `id` | `String` | User ID (used for API calls, e.g. `startDm`, `bulkAddMembers`) |
| `name` | `String` | Username — used for search matching and API |
| `fullName` | `String?` | Full display name set during registration |
| `photoUrl` | `String?` | Profile photo URL; null → show initials avatar |
| `isOnline` | `bool` | Always `false` at present (not populated by the API) |

## Computed Properties

| Property | Returns | Description |
|----------|---------|-------------|
| `displayName` | `String` | `fullName` if non-empty, otherwise `name` |
| `avatarInitial` | `String` | First character of `name`, uppercased |

## Dependencies

- Created by [[../../data/social_api_client]] (`searchUsers`)
- Consumed by [[../../../presentation/screens/add_conversation_screen]], [[../../../presentation/screens/group_manage_screen]]
