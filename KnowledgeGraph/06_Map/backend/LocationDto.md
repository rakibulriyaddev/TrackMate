---
title: LocationDto.cs
type: file
cs_path: TrackMate.Domain/DTOs/LocationDto.cs
---

# LocationDto.cs

## Purpose

Read-only location snapshot returned inside `GroupMemberDto`. Carries the four fields the client needs to render a member's pin on the map.

## Key Classes / Functions

- **`LocationDto`** — response shape for a member's last known position

## Data Flow / Sequence

```
GroupMemberDto.Location : LocationDto
  ← populated by SocialController when building group responses
```

## Dependencies

- [[GroupMemberDto]] — embeds `LocationDto` as the `Location` property
- [[UpdateLocationRequest]] — the write-side counterpart (split into its own file)

## Notes

`UpdatedAt` is set server-side from `UserLocation.UpdatedAt` at query time; the client never sends it.
