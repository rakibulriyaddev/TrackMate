---
title: nearby_user.dart
type: file
dart_path: lib/features/home/domain/models/nearby_user.dart
---

# nearby_user.dart

## Purpose

Value object for a user returned by the nearby-users API (`GET /api/social/users/nearby`). Same shape/getters as [[friend]], plus a distance in meters and a formatted label. Used by [[../presentation/screens/add_conversation_screen|add_conversation_screen]]'s nearby banner and bottom sheet.

## Key Class

**`NearbyUser`** — `const` constructor, all fields final.

## Fields

| Field | Type | Description |
|-------|------|-------------|
| `id` | `String` | User ID (used for `startDm`) |
| `name` | `String` | Username |
| `fullName` | `String?` | Full display name |
| `photoUrl` | `String?` | Profile photo URL; null → show initials avatar |
| `distanceMeters` | `double` | Straight-line distance from the caller |

## Computed Properties

| Property | Returns | Description |
|----------|---------|-------------|
| `displayName` | `String` | `fullName` if non-empty, otherwise `name` — same rule as [[friend]] |
| `avatarInitial` | `String` | First character of `name`, uppercased |
| `distanceLabel` | `String` | `< 1000m` → `"{round} m"`, else `"{1 decimal} km"` — duplicates [[../../../_Shared/frontend/geo_utils|geo_utils.dart]]'s `formatDistance` rounding rule locally rather than importing it, since this model has no other dependency on that file |

## Dependencies

- Created by [[social_api_client]] (`getNearbyUsers`)
- Consumed by [[../presentation/screens/add_conversation_screen]]
