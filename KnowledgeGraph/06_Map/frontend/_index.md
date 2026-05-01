---
title: 06_Map/frontend/
type: index
---

# 06_Map / frontend

Single widget that renders a live map of all group members and continuously uploads the current user's position.

## Files

| Name | Layer | Purpose |
|------|-------|---------|
| [[map_tab]] | Presentation | flutter_map view; polls group member locations every 10 s; pushes own GPS every 15 s |

## Polling Loops
```
MapTab (mounted)
    ├─ Timer(10 s) → SocialApiClient.getGroup(groupId)
    │                    → GET /api/social/groups/{id}
    │                    → update member pins on map
    │
    └─ Timer(15 s) → SocialApiClient.updateLocation(groupId, lat, lng)
                         → PUT /api/social/groups/{id}/location
```

## Dependencies
- [[04_Home/frontend/social_api_client|social_api_client]] — `getGroup()` and `updateLocation()` calls
- [[04_Home/backend/GroupModel|GroupModel]] / [[04_Home/backend/GroupMemberDto|GroupMemberDto]] — data shape returned by the group endpoint
- [[06_Map/backend/UserLocation|UserLocation]] / [[06_Map/backend/LocationDto|LocationDto]] — backend storage of positions
