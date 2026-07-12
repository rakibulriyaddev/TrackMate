---
title: startup_gate.dart (removed)
type: file
dart_path: lib/startup_gate.dart
---

# startup_gate.dart — REMOVED

`lib/startup_gate.dart` was deleted. Its component, `StartupGate`, no longer exists. This note is kept as a pointer for any old links, per KG convention (notes are never deleted), rather than describing current code.

## What replaced it

Everything `StartupGate` used to do — await the shared startup-info future, set [[../../_Shared/frontend/app_router|app_router]]'s `initialRouteProvider`, and show a retry UI on failure — was folded directly into [[splash_screen|SplashScreen]]. See that note for the full strictly-ordered fetch → route-decision → retry sequence (`_awaitStartupInfo()`, `_FetchState`).

Cold-start chain is now:

```
SplashScreen (fetch + route decision + retry, in place)
        ↓ onComplete (only once a real success answer is in)
LocationGate
        ↓
App
```

previously:

```
SplashScreen (animation + fetch-settle only)
        ↓
LocationGate
        ↓
StartupGate (fetch decision + retry screen)
        ↓
App
```

## Why it was removed

The old split had `SplashScreen` merely wait for the fetch to *settle* (swallowing the error) while a separate downstream `StartupGate` was the only place that actually looked at success/failure and decided the route or showed a retry screen. This meant a failed fetch was invisible until *after* the splash animation had already finished and handed off — the user would sit through the full intro, past `LocationGate`, and only then see a "Can't Reach Server" screen. Merging the decision into splash itself means the retry loop happens on the very first screen, with no extra hop, and no separate widget needs its own `didUpdateWidget` re-fetch wiring — `SplashScreen` already had `initState`/`didUpdateWidget` for this purpose.

## Dependencies (historical)

- [[../../_Shared/frontend/app_router|app_router]] — `initialRouteProvider`, now set by [[splash_screen|SplashScreen]] instead
- [[../../features/auth/auth_routes|auth_routes]] — `AuthRoutes.home`, `AuthRoutes.login`
- [[main]] — used to own `startupInfoFuture` and pass it down along with `onRetry`; now passes both directly to [[splash_screen|SplashScreen]]
