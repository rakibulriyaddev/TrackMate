---
title: 06_Map/frontend/
type: index
---

# 06_Map / frontend

Single widget that renders a live map of all group members, with in-app turn-by-turn-style navigation to a selected member. Own-position upload is handled elsewhere (see [[../../_Shared/frontend/location_upload_service|location_upload_service]]) — this tab only reads.

## Files

| Name | Layer | Purpose |
|------|-------|---------|
| [[map_tab]] | Presentation | flutter_map view; polls group member locations every 30 s; draws an OSRM route + ETA banner when navigating to a member |

## Polling Loops
```
MapTab (mounted)
    └─ Timer(30 s) → isGroup ? SocialApiClient.getGroup(groupId)
                              : SocialApiClient.getDmLocation(conversationId)
                         → update member pins on map
                         → if navigating: re-fetch OSRM route to _navTarget
```

## In-App Navigation
Tapping "Navigate" on a selected member fetches a driving route from the public OSRM demo server (`router.project-osrm.org`, no API key) and draws it as a polyline on the map, with a distance/ETA banner. Replaces the old Google Maps deep-link. See [[map_tab]] for details.

## Dependencies
- [[04_Home/frontend/social_api_client|social_api_client]] — `getGroup()` and `getDmLocation()` calls
- [[04_Home/backend/GroupModel|GroupModel]] / [[04_Home/backend/GroupMemberDto|GroupMemberDto]] — data shape returned by the group endpoint
- [[06_Map/backend/UserLocation|UserLocation]] / [[06_Map/backend/LocationDto|LocationDto]] — backend storage of positions
- OSRM public routing API (external, unauthenticated) — driving-profile route geometry for in-app navigation
