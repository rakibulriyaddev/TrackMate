---
title: location_status_service.dart
type: file
dart_path: lib/core/services/location_status_service.dart
---

# location_status_service.dart

## Purpose

Runtime (post-splash) location awareness — the single source of truth for "is location actually usable right now" across the app. Distinct from splash's own one-time startup fetch: this stays live for the rest of the app's lifetime, since the user can turn location off (or revoke permission) at any point after reaching home. Read by [[../../04_Home/frontend/home_screen|home_screen]]'s non-blocking reminder banner and [[../../06_Map/frontend/map_tab|map_tab]]'s hard gate — location never blocks app entry (see [[../../02_LocationPermission/_index|02_LocationPermission]]), it's only mandatory for viewing others' location on the map.

## Key Members

| Member | Type | Description |
|--------|------|-------------|
| `locationAvailableNotifier` | `ValueNotifier<bool>` (global) | `true` when the device's location service is on **and** the app holds `whileInUse`/`always` permission. Read directly by UI via `ValueListenableBuilder`. |
| `LocationStatusMonitor` | class | `start()` subscribes to `Geolocator.getServiceStatusStream()` (fires the instant the OS GPS toggle changes) and calls `recheck()`; `recheck()` re-derives the notifier from `Geolocator.isLocationServiceEnabled()` + `Geolocator.checkPermission()`; `dispose()` cancels the subscription. |
| `locationStatusMonitor` | `LocationStatusMonitor` (singleton) | Started once in [[main|main]]`.RootApp.initState()`, disposed in its `dispose()`. |
| `attemptEnableLocation()` | `Future<void>` function | Shared "fix it" action used by both the home banner's Enable tap and the map gate's Enable Location button. |

## `attemptEnableLocation()` — ordering matters

```
checkPermission()
  ├─ denied → requestPermission()   ← native "While using the app / Only this time / Deny" chooser
  ├─ deniedForever → openAppSettings()
  └─ whileInUse/always (granted) →
        isLocationServiceEnabled()?
          └─ false → openLocationSettings()   ← no native in-app dialog exists for this
        ↓
recheck()
```

Permission is checked/requested **before** the GPS-service toggle, deliberately — on Android the permission grant is independent of whether location services are on, so `requestPermission()` can show the native chooser regardless of the GPS toggle state. Checking service-enabled first would skip that chooser entirely whenever GPS happened to be off (this was an actual bug found and fixed during development — see [[../../01_Startup/frontend/splash_screen|splash_screen]]'s Notes for the equivalent ordering issue splash's now-removed location gate once had).

## Why permission changes need a resume-recheck

`Geolocator.getServiceStatusStream()` gives real-time GPS-toggle events, but there is no equivalent stream for permission grants/revokes — the only way to notice those is to actively check again. [[main|main]]'s `RootApp` calls `locationStatusMonitor.recheck()` on every `AppLifecycleState.resumed` (covers returning from the Settings app, task switcher, or the quick-settings shade) to catch permission changes the stream can't report.

## Known gap

No automatic permission request happens anywhere in the app currently — the native chooser only ever fires when the user taps Enable on the home banner or the map gate. This was a deliberate scope cut, not yet decided whether a one-time automatic prompt after login should be added.

## Dependencies

- `geolocator` package — `getServiceStatusStream()`, `isLocationServiceEnabled()`, `checkPermission()`, `requestPermission()`, `openAppSettings()`, `openLocationSettings()`
- Started/disposed by [[main|main]]
- Read by [[../../04_Home/frontend/home_screen|home_screen]] (`_LocationOffBanner`)
- Read by [[../../06_Map/frontend/map_tab|map_tab]] (`_LocationRequiredGate`)
- Read by [[location_upload_service|location_upload_service]] (`_upload()` skips its tick while unavailable)
