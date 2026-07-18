---
title: 06_Map/
type: index
---

# 06_Map

Live location sharing inside a group conversation. The Map tab polls member positions every 30 s and offers in-app navigation to a selected member (route + ETA drawn on the map itself, via the public OSRM routing API — no more handing off to Google Maps). Location uploading is handled globally by `LocationUploadService` (started in `HomeScreen`) — `MapTab` no longer owns an upload timer. Rendered as the second tab inside [[05_Conversation/_index|ConversationScreen]].

## Backend
[[06_Map/backend/_index|backend/]] — `UserLocation` document, `LocationDto`, location upsert endpoint on `SocialController`.

## Frontend
[[06_Map/frontend/_index|frontend/]] — `MapTab` widget (30 s poll loop for member locations; OSRM-based in-app navigation to a selected member).

## Architectural Change (previous → current)
| Concern | Before | After |
|---------|--------|-------|
| Location upload | `_locationTimer` inside `MapTab` (15 s, toggle-gated) | `LocationUploadService` singleton in `HomeScreen` (30 s, always-on while logged in) |
| Location poll | `_pollTimer` in `MapTab` every 10 s | `_pollTimer` in `MapTab` every 30 s |
| Sharing toggle | User-facing "Share Location" button in `MapTab` | Removed — upload runs automatically |

## Cross-links
- Hosted inside: [[05_Conversation/_index|05_Conversation]] (tab 2 of `ConversationScreen`)
- Group data sourced from: [[04_Home/_index|04_Home]] (`GroupModel`, `GroupMemberDto`)
- Infrastructure: [[_Shared/_index|_Shared]]
