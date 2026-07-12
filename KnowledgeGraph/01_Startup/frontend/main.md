---
title: main.dart
type: file
dart_path: lib/main.dart
---

# main.dart

## Purpose

Application entry point. Initialises Flutter bindings, preserves the native splash screen until the first frame renders, wraps the widget tree in Riverpod's `ProviderScope`, and sequences the startup screens.

## Key Classes

- **`main()`** — Calls `WidgetsFlutterBinding.ensureInitialized()`, preserves the native splash via `FlutterNativeSplash.preserve()`, then runs `ProviderScope > RootApp`.
- **`RootApp`** (`StatefulWidget`) — Owns the `_showSplash` boolean and `_startupInfoFuture`. Renders **one persistent `MaterialApp`** for the entire app lifetime — its `home` is a `Stack` of whichever startup phase is current plus [[../../_Shared/frontend/update_dialog|update_dialog]]'s `UpdateOverlay` on top, always. `_phaseContent()` switches between `SplashScreen` (while `_showSplash`) and `LocationGate > StartupGate > App` (after).
- **`_startupInfoFuture`** — a `late final Future<({String version, bool isAuthenticated})>` initialized via `_fetchStartupInfo()` **in the field initializer**, so it starts running the moment `RootApp`'s state is created — in parallel with the splash animation and the location-permission check, not after them.
- **`_fetchStartupInfo()`** — fetches the frontend version and calls [[../../_Shared/frontend/app_version_service|app_version_service]]`.fetchStartupInfo()` (backend version + server-confirmed `isAuthenticated`, sending the stored JWT if present), compares versions via [[../../_Shared/frontend/update_checker|update_checker]]`.compareVersions()` and sets `updateSeverityNotifier.value`, then returns the info record for [[startup_gate|StartupGate]] to consume (routing decision).

## Startup Sequence

```
main()
  └─ ProviderScope
       └─ RootApp  (single MaterialApp, home: Stack[_phaseContent(), UpdateOverlay])
            ├─ (showSplash=true)  → SplashScreen
            └─ (showSplash=false) → LocationGate → StartupGate → App

   _startupInfoFuture kicked off in initState, in parallel with all of the above
```

1. Native splash is preserved until `addPostFrameCallback` removes it (first real frame).
2. `_startupInfoFuture` starts immediately (field initializer) — independent of splash/location.
3. Flutter `SplashScreen` runs its fixed ~3.5s animation, regardless of whether the fetch has resolved.
4. `onComplete` flips `_showSplash` false → [[location_gate|LocationGate]] checks GPS permission (blocks if disabled) → [[startup_gate|StartupGate]] awaits the *same* `_startupInfoFuture` (no second network call) to set `initialRouteProvider`, then reveals `App`.
5. Whenever `_startupInfoFuture` resolves — typically well inside step 3's window — `updateSeverityNotifier` is set and `UpdateOverlay` renders immediately on top of *whichever phase is currently showing* (splash, the location-blocked screen, `StartupGate`'s spinner, or the routed app), because the overlay is a `Stack` sibling of the entire tree, not just of `App()`.

## Dependencies

- [[splash_screen]] — animated splash widget
- [[location_gate]] — GPS permission gate
- [[startup_gate]] — awaits the shared startup-info future, sets the router's initial route
- [[app]] — root `MaterialApp.router` (routing/theme only; no longer owns the update overlay)
- [[../../_Shared/frontend/app_version_service|app_version_service]], [[../../_Shared/frontend/update_checker|update_checker]], [[../../_Shared/frontend/update_dialog|update_dialog]] — startup update check + overlay

## Notes

`FlutterNativeSplash.preserve/remove` ensures there is no blank frame between native launch image and the Flutter splash animation.

The update overlay used to live inside `App()`'s `MaterialApp.router` builder, so it only ever appeared after the splash→location→auth chain finished and GoRouter had already picked a route — meaning a user could sit through the whole splash animation without ever seeing a pending update. Moving both the fetch (to `RootApp.initState`) and the overlay (to `RootApp.build`, wrapping every phase) up to this file fixes that: the fetch now races the splash timer instead of waiting for it, and the overlay can render over any phase, not just the final routed screen. See [[../../_Shared/Release|Release]] for the full mechanism.
