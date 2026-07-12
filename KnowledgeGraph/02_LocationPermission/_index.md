---
title: 02_LocationPermission/
type: index
---

# 02_LocationPermission

**Superseded.** This feature used to guard the entire app behind a location permission check before anything user-facing rendered (`LocationGate`, then later folded into splash as a pre-fetch gate). That model was reversed: **location must never block app entry.** The standalone gate widget this folder documented is deleted — see [[frontend/location_gate|location_gate (removed)]] for the full history.

Location awareness today is non-blocking almost everywhere and lives in [[_Shared/frontend/location_status_service|location_status_service]] (`_Shared/frontend/`, not this folder, since it's consumed by startup, home, and map alike):

- [[04_Home/frontend/home_screen|home_screen]] — reminder banner only, never blocks
- [[06_Map/frontend/map_tab|map_tab]] — the one hard gate that remains, since viewing others' live location requires your own location to be on

## Frontend
[[02_LocationPermission/frontend/_index|frontend/]] — historical: the removed `LocationGate` widget note.

## Cross-links
- Previous: [[01_Startup/_index|01_Startup]] — no longer gates on location at all
- Infrastructure: [[_Shared/_index|_Shared]] — `location_status_service`, the current source of truth for location awareness
