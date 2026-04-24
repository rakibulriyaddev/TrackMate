---
title: location_gate.dart
type: file
dart_path: lib/location_gate.dart
---

# location_gate.dart

## Purpose

A guard widget that wraps the app and blocks access until GPS permission is granted. Shows an animated error screen with actionable buttons for all denial states.

## Key Classes

- **`LocationGate`** (`StatefulWidget`) — Accepts a `child` widget. Renders the child only when permission is `granted`; otherwise shows a blocking UI.
- **`_LocationGateState`** — Drives permission checking and two `AnimationController`s (icon pop-in + content slide).
- **`_PermissionStatus`** (enum) — `checking | granted | denied | deniedForever | serviceDisabled`

## Key Methods

| Method | Description |
|---|---|
| `_checkPermission()` | Checks `Geolocator.isLocationServiceEnabled()` then `checkPermission()` / `requestPermission()`. Updates `_status`. |
| `_showDenied(status)` | Sets denied state and fires both animation controllers. |
| `_openSettings()` | Opens app settings via `Geolocator.openAppSettings()`, waits 800ms, re-checks permission. |
| `_openLocationSettings()` | Opens device location settings, then re-checks. |

## Permission State Machine

```
checking
  ├─ service disabled → serviceDisabled (orange icon, "Open Location Settings")
  ├─ denied → request permission
  │    ├─ denied again → denied ("Allow Location Access")
  │    └─ deniedForever → deniedForever ("Open Settings")
  └─ granted → renders child widget
```

## Dependencies

- Used by [[main]] — `LocationGate(child: App())`
- Uses `geolocator` package

## Notes

On the "denied" state a "Try Again" secondary button is shown so users can re-trigger the permission dialog without going to settings. This button is hidden for `deniedForever` since the dialog cannot be shown again — only settings can fix it.
