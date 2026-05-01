---
title: LocationDto.cs
type: file
cs_path: TrackMate.Domain/DTOs/LocationDto.cs
---

# LocationDto.cs

## `LocationDto`

Location coordinates as returned inside `GroupMemberDto`.

| Property | Type | Description |
|----------|------|-------------|
| `Latitude` | `double` | WGS-84 latitude |
| `Longitude` | `double` | WGS-84 longitude |
| `Accuracy` | `double` | GPS accuracy in metres |
| `UpdatedAt` | `DateTime` | When the location was last uploaded |

## `UpdateLocationRequest`

Request body for `PUT /api/social/location`.

| Property | Type |
|----------|------|
| `Latitude` | `double` |
| `Longitude` | `double` |
| `Accuracy` | `double` |
