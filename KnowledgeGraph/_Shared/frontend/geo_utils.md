---
title: geo_utils.dart
type: file
dart_path: lib/core/utils/geo_utils.dart
---

# geo_utils.dart

## Purpose

Straight-line (haversine) distance helpers — "how far away is this person right now", as opposed to OSRM route distance (which requires an active in-app navigation and only applies to the map tab's Navigate flow). Extracted as a shared util after the same formula/formatting was found duplicated in [[../../06_Map/frontend/map_tab|map_tab.dart]] (per-avatar distance captions) and [[../../05_Conversation/frontend/conversation_screen|conversation_screen.dart]] (DM app-bar distance subtitle).

## Key Class

**`GeoUtils`** — static-only, private constructor (`GeoUtils._()`).

| Method | Signature | Description |
|--------|-----------|--------------|
| `haversineMeters` | `(LatLng a, LatLng b) → double` | Standard haversine formula, Earth radius 6371000m |
| `formatDistance` | `(double meters) → String` | `< 1000` → `"{round} m"`, else `"{1 decimal} km"` |

## Notes

- Mirrors the backend's private `HaversineMeters` helper in [[../../04_Home/backend/SocialController|SocialController.cs]] — same formula, independently implemented on each side (no shared code across the client/server boundary), used for the nearby-users feature there vs. map/DM distance here.
- `formatDistance`'s rounding rule was already established by `map_tab.dart`'s original private `_NavBanner._fmtDistance` (route distance) before this file existed — kept identical so route distance and straight-line distance read consistently in the same UI.

## Dependencies

- `latlong2` package — `LatLng`
- Used by [[../../06_Map/frontend/map_tab|map_tab.dart]] (`_distanceLabelFor`, per-avatar captions)
- Used by [[../../05_Conversation/frontend/conversation_screen|conversation_screen.dart]] (`_fetchDmLocation`, app-bar subtitle)
