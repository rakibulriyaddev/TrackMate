---
title: location_gate.dart (removed)
type: file
dart_path: lib/location_gate.dart
---

# location_gate.dart — REMOVED

`lib/location_gate.dart` was deleted. Its component, `LocationGate` (a widget that wrapped the app and blocked access until GPS permission was granted), no longer exists. This note is kept as a pointer for old links, per KG convention, rather than describing current code.

## What replaced it

`LocationGate`'s responsibility went through two moves before landing where it is now:

1. Folded into [[../../01_Startup/frontend/splash_screen|SplashScreen]] as a pre-fetch location gate (checking permission/service before starting the version+auth fetch, blocking splash on denial).
2. That splash-level gating was then **removed entirely** — the product decision became "location must never block app entry." Splash now has zero location involvement (see [[../../01_Startup/frontend/splash_screen|splash_screen]]'s Notes for the full history).

Location awareness today lives in [[../../_Shared/frontend/location_status_service|location_status_service]] (`locationAvailableNotifier`, started app-lifetime in [[../../01_Startup/frontend/main|main]]) and is surfaced two ways, neither of which blocks entry:

- [[../../04_Home/frontend/home_screen|home_screen]] — a non-blocking, non-dismissing reminder banner
- [[../../06_Map/frontend/map_tab|map_tab]] — a **hard gate** replacing the map itself (the one place location is genuinely mandatory, since viewing others' live location requires your own location to be on)

## Why it was removed (each step)

- Step 1 (folded into splash): avoided a second gate widget doing its own separate permission-check UI right after splash's own fetch-wait UI — one screen, one state machine.
- Step 2 (location gating removed from splash entirely): blocking cold-start entry on location was too aggressive — a user should be able to open the app, browse conversations, and chat without location ever being on. Location only matters for the map, so that's the only place it now blocks.

## Dependencies (historical)

- Used by `main.dart`'s `RootApp` — `LocationGate(child: App())`
- Used the `geolocator` package directly (permission/service checks, `openAppSettings()`/`openLocationSettings()`)
