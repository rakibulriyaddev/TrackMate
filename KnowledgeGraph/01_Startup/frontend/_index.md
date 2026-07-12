---
title: 01_Startup/frontend/
type: index
---

# 01_Startup / frontend

Flutter app bootstrap: `main()`'s `RootApp` initializes Riverpod, kicks off the version/auth check, plays the splash animation, gates on device location, then hands off to the routed `App` widget.

## Files

| Name | Purpose |
|------|---------|
| [[main]] | `main()`/`RootApp` — initializes `ProviderScope`, owns the startup-info fetch and the persistent update overlay, sequences splash → location gate → startup gate → `App` |
| [[splash_screen]] | Fixed ~3.5s animated splash, shown first regardless of any check's progress |
| [[startup_gate]] | Awaits the startup-info fetch `RootApp` already started; sets the router's initial route (home vs. login) before `App` mounts |
| [[../../02_LocationPermission/frontend/location_gate\|location_gate]] | Blocks on device location service/permission before `StartupGate` runs |

## Data Flow
```
RootApp.initState → _startupInfoFuture (version + server-confirmed isAuthenticated) kicked off
        ↓ (parallel, not sequential)
SplashScreen (fixed ~3.5s animation)
        ↓ onComplete
LocationGate (blocks if device location disabled)
        ↓ granted
StartupGate (awaits the *same* _startupInfoFuture) → sets initialRouteProvider
        ↓ ready
App (GoRouter mounts already routed to / or /login)

UpdateOverlay renders on top of ALL of the above, the instant updateSeverityNotifier is set —
independent of which phase is currently showing.
```

## Dependencies
- [[_Shared/frontend/app_router|app_router]] — `initialRouteProvider` + GoRouter instance that drives post-startup routing
- [[_Shared/frontend/app|app]] — Root routed widget
- [[_Shared/frontend/app_version_service|app_version_service]] — the combined version + auth fetch
- [[_Shared/frontend/update_dialog|update_dialog]] — `UpdateOverlay`, now rendered at the `RootApp` level
