---
title: 06_Map/backend/
type: index
---

# 06_Map / backend

Location storage and retrieval. Location update endpoints live on `SocialController` (see [[04_Home/backend/SocialController|SocialController]]).

## Files

| Name | Purpose |
|------|---------|
| [[UserLocation]] | MongoDB document: one document per user — `Id = userId`, `Latitude`, `Longitude`, `UpdatedAt` |
| [[LocationDto]] | Response DTO: location snapshot embedded in `GroupMemberDto` |
| [[UpdateLocationRequest]] | Request DTO: `PUT /api/social/groups/{id}/location` body |

## Key Design Decisions
- `UserLocation.Id = userId` — upsert by primary key means one document per user, zero index overhead
- Location is embedded in `GroupMemberDto` (returned with group data) so the client gets positions in a single group fetch rather than N individual calls
- The actual `PUT /api/social/groups/{id}/location` endpoint is in [[04_Home/backend/SocialController|SocialController]] because location updates are part of the social/group lifecycle
