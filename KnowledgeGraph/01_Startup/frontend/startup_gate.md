---
title: startup_gate.dart
type: file
dart_path: lib/startup_gate.dart
---

# startup_gate.dart

## Purpose

Sits between [[location_gate|LocationGate]] and [[../../_Shared/frontend/app|App]] in the cold-start chain. Doesn't itself fetch anything — it awaits the startup-info `Future` that [[main|RootApp]] already kicked off at boot, then uses the result to set the router's initial destination before `App()` (and its `GoRouter`) ever mounts.

## Key Class

**`StartupGate`** (`ConsumerStatefulWidget`) — takes `child` (the widget to reveal once ready) and `startupInfoFuture` (a `Future<({String version, bool isAuthenticated})>` owned by `RootApp`, not created here).

- `initState` → `_waitForStartupInfo()`: awaits `widget.startupInfoFuture`, then sets [[../../_Shared/frontend/app_router|app_router]]'s `initialRouteProvider` to `AuthRoutes.home` or `AuthRoutes.login` per `info.isAuthenticated`, then reveals `child`.
- While waiting, renders a small spinner (`Color(0xFF0A1628)` background, `Color(0xFF00C2FF)` indicator) — visually matching [[location_gate|LocationGate]]'s own "checking" state.

## Why it doesn't fetch itself

The version/auth fetch (via [[../../_Shared/frontend/app_version_service|app_version_service]]`.fetchStartupInfo()`) is kicked off once in `RootApp.initState()`, *before* the splash animation even finishes, so [[../../_Shared/frontend/update_dialog|update_dialog]]'s `UpdateOverlay` can appear as early as the splash screen. `StartupGate` just awaits that same shared `Future` for routing purposes — if it called `fetchStartupInfo()` again itself, the endpoint would be hit twice per cold start for no benefit.

## Dependencies

- [[../../_Shared/frontend/app_router|app_router]] — `initialRouteProvider`
- [[../../features/auth/auth_routes|auth_routes]] — `AuthRoutes.home`, `AuthRoutes.login`
- [[main]] — owns and passes down `startupInfoFuture`

## Notes

Rendering the "not ready" state as a bare `Scaffold` (not its own `MaterialApp`) is deliberate — by this point in the tree it's already inside `RootApp`'s single persistent `MaterialApp` (see [[main]]), so it doesn't need to provide its own `Directionality`/`Theme` context.
