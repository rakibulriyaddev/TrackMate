---
title: NearbyUserDto.cs
type: file
cs_path: TrackMate.Domain/DTOs/NearbyUserDto.cs
---

# NearbyUserDto.cs

## `NearbyUserDto`

Response shape for `GET /api/social/users/nearby` — one entry per nearby user, closest first.

| Property | Type | Description |
|----------|------|-------------|
| `Id` | `string` | AccountModel ID (used for `startDm`) |
| `Name` | `string` | Resolved display name (`GetNameMapAsync` — full name, or username, or raw id) |
| `FullName` | `string?` | From `AccountModel.FullName` |
| `PhotoUrl` | `string?` | From `AccountModel.PhotoUrl` |
| `DistanceMeters` | `double` | Straight-line (haversine) distance from the caller, in meters |

## Dependencies

- Produced by [[SocialController]]'s `GetNearbyUsers`
- Consumed by [[../../04_Home/frontend/nearby_user|nearby_user.dart]] (`NearbyUser.fromJson`-equivalent parsing in `SocialApiClient.getNearbyUsers`)
