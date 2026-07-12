---
title: 01_Startup/frontend/
type: index
---

# 01_Startup / frontend

Flutter app bootstrap: `main()`'s `RootApp` initializes Riverpod, plays the splash animation (which fully owns its own version/auth fetch, route decision, and retry), then hands off straight to the routed `App` widget. **Location is never part of this chain** — app entry must never block on location; see [[../../02_LocationPermission/_index|02_LocationPermission]] for where that decision lives now.

## Files

| Name | Purpose |
|------|---------|
| [[main]] | `main()`/`RootApp` — initializes `ProviderScope`, owns the persistent update overlay and the app-lifetime location monitor, sequences splash → `App` |
| [[splash_screen]] | Animated splash, shown first; self-contained fetch in a strictly-ordered state machine (waiting → success/error), sets the router's initial route itself, shows an in-place retry banner on failure, blocks until any update-available dialog is resolved — no location involvement |

`startup_gate` and `location_gate` (separate gate widgets that used to sit between splash and `App`) were both removed — see [[startup_gate|startup_gate (removed)]] and [[../../02_LocationPermission/frontend/location_gate|location_gate (removed)]]. Their responsibilities were folded into `SplashScreen` in turn, and splash's location-gating was then itself removed once "location must never block app entry" became the explicit product decision.

## Data Flow
```
RootApp.initState → locationStatusMonitor.start() (app-lifetime, unrelated to the phase switch below)
        ↓
SplashScreen intro animation (~1.8s, fixed timing)
        ↓
SplashScreen._awaitStartupInfo(_fetchStartupInfo())  — strictly ordered, re-entrant on retry:
        ├─ waiting → small spinner shown near bottom of splash
        ├─ success → sets initialRouteProvider (home/login per isAuthenticated)
        │              ↓
        │           blocks on _waitForUpdateDialogResolved() if an update was flagged:
        │             minor → unblocks once user taps Later/Update (dialog closes HERE, on splash)
        │             major → never unblocks — splash (and app) stays parked until an update lands
        │              ↓
        │           fade out → onComplete()
        └─ error   → soft "Can't reach server" banner (auto-hides 3s) + persistent Retry button
                        ↓ user taps Retry → _retryFetch() calls _awaitStartupInfo(_fetchStartupInfo()) again
                        ↺ loops back to "waiting" (no animation replay, no navigation)
        ↓ onComplete (only reached via the success branch)
App (GoRouter mounts already routed to / or /login) — mounts directly, no gate widget at all

A real server response is mandatory — the app never guesses home vs. login on a failed fetch,
and never proceeds past splash without one. Location status is checked nowhere in this chain.

UpdateOverlay renders on top of ALL of the above the instant updateSeverityNotifier is set, as a
Stack sibling — but splash's blocking wait (above) means it only ever gets the chance to render
over splash; it never reaches login/home since nothing proceeds past splash while it's open.
```

## Dependencies
- [[_Shared/frontend/app_router|app_router]] — `initialRouteProvider` + GoRouter instance that drives post-startup routing
- [[_Shared/frontend/app|app]] — Root routed widget
- [[_Shared/frontend/app_version_service|app_version_service]] — the combined version + auth fetch, owned by splash
- [[_Shared/frontend/update_dialog|update_dialog]] — `UpdateOverlay`, rendered at the `RootApp` level
- [[_Shared/frontend/location_status_service|location_status_service]] — app-lifetime location monitor, started here, unrelated to this chain's routing
