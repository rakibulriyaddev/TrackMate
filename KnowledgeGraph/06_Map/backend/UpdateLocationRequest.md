---
title: UpdateLocationRequest.cs
type: file
cs_path: TrackMate.Domain/DTOs/UpdateLocationRequest.cs
---

# UpdateLocationRequest.cs

## Purpose

Request body for `PUT /api/social/groups/{id}/location`. Carries the three fields the client sends when pushing a GPS fix.

## Key Classes / Functions

- **`UpdateLocationRequest`** — `Latitude`, `Longitude`, `Accuracy`

## Data Flow / Sequence

```
Client GPS fix
  → PUT /api/social/groups/{id}/location  { body: UpdateLocationRequest }
  → SocialController.UpdateLocationAsync
  → UserLocation upsert in MongoDB
```

## Dependencies

- [[LocationDto]] — the read-side counterpart (returned in group responses)
- [[UserLocation]] — the MongoDB document this request writes to

## Notes

`Accuracy` is in metres. The server does not validate min/max bounds — the client is expected to filter out unreliable fixes before sending.
