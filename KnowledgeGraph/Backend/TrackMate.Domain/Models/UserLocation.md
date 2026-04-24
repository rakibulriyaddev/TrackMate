---
title: UserLocation.cs
type: file
cs_path: TrackMate.Domain/Models/UserLocation.cs
---

# UserLocation.cs

## Purpose

Stores a user's last known GPS position. One document per user — each `PUT /api/social/location` call upserts this record.

## `UserLocation` — MongoDB collection: `userlocation`

| Field | Type | Description |
|-------|------|-------------|
| `Latitude` | `double` | WGS-84 latitude |
| `Longitude` | `double` | WGS-84 longitude |
| `Accuracy` | `double` | GPS accuracy in metres |
| `LastUpdated` | `DateTime` | UTC timestamp of last update |

**ID**: `userId` — one location document per user. Upsert overwrites the previous location.

## Notes

- Location is fetched when loading group data (`GetGroup`, `GetGroups`) to populate `GroupMemberDto.Location`.
- The client polls every 10 seconds and uploads every 15 seconds while sharing is enabled.
- There is no location history — only the most recent position is stored.
