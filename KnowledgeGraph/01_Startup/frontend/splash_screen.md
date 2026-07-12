---
title: splash_screen.dart
type: file
dart_path: lib/splash_screen.dart
---

# splash_screen.dart

## Purpose

Animated brand splash shown first at cold start. It is the single gate for the startup fetch (version + server-confirmed auth): plays its intro animation, then awaits its own fetch, sets the router's initial route on success, and surfaces an in-place error banner + retry button on failure. **It has zero involvement with location** — that was tried in an earlier iteration and deliberately removed; app entry must never block on location (see [[../../02_LocationPermission/_index|02_LocationPermission]] and [[../../_Shared/frontend/location_status_service|location_status_service]] for where location awareness actually lives now).

## Key Class

**`SplashScreen`** (`ConsumerStatefulWidget`) — takes only `onComplete: VoidCallback`. Fully self-contained: it creates its own `AppVersionService`, owns its own fetch future, and retries itself — no props from [[main|RootApp]] beyond the completion callback.

`_SplashScreenState` tracks fetch progress with `_FetchState { waiting, error, success }` plus `_showErrorBanner` (for the auto-dismissing banner) and an `_errorBannerTimer`.

## Sequence

1. **Intro animation** (`_startSequence()`, fixed timing, unaffected by network): logo scale-in (200ms delay, 900ms) → ripple waves start (500ms delay) → title/subtitle slide-fade in (300ms delay, 800ms) → hold 800ms.
2. Hold finishes → `_awaitStartupInfo(_fetchStartupInfo())` starts the fetch/retry state machine:
   1. `setState`: `_fetchState = waiting`, `_showErrorBanner = false`. UI: a small 22px `CircularProgressIndicator` (`Color(0xFF00C2FF)`) near the bottom of the screen (`Positioned(bottom: 90)`), above the dots indicator.
   2. `await` the future returned by `_fetchStartupInfo()`.
   3. **On success**: set [[../../_Shared/frontend/app_router|app_router]]'s `initialRouteProvider` to `AuthRoutes.home`/`AuthRoutes.login` per `info.isAuthenticated` → `setState(_fetchState = success)` (spinner/banner area collapses to nothing) → `await _waitForUpdateDialogResolved()` (resolves immediately if no update; blocks until `Later`/`Update` tapped for a minor update; never resolves for a major/forced update) → `await _fadeOutController.forward()` → `widget.onComplete()`.
   4. **On error** (future throws): `setState`: `_fetchState = error`, `_showErrorBanner = true`. UI shows a red "Can't reach server" banner (`AnimatedOpacity`, auto-hides itself after 3s via `_errorBannerTimer`) stacked **above** a persistent gradient "Retry" button that does **not** auto-hide.
3. **User taps Retry** → `_retryFetch()` calls `_awaitStartupInfo(_fetchStartupInfo())` again directly (no external prop reassignment, no `didUpdateWidget` — splash owns the whole loop itself). Repeats until success; there is no retry limit and no fallback route is ever guessed.

```
intro animation (fixed ~1.8s)
        ↓
_awaitStartupInfo(_fetchStartupInfo())
   ├─ waiting  → spinner shown, awaiting fetch
   ├─ success  → set initialRouteProvider → wait update dialog → fade out → onComplete()
   └─ error    → soft banner (auto-hides 3s) + persistent Retry button
                        ↓ user taps Retry
                 _retryFetch() → _awaitStartupInfo(_fetchStartupInfo()) again
                        ↺ (loops until success)
```

- **`_fetchStartupInfo()`** — fetches the frontend version, calls [[../../_Shared/frontend/app_version_service|app_version_service]]`.fetchStartupInfo()` (backend version + server-confirmed `isAuthenticated`), compares versions via [[../../_Shared/frontend/update_checker|update_checker]]`.compareVersions()` and sets `updateSeverityNotifier.value`. Moved here from `RootApp` since splash is the only consumer.
- **`_loadVersions()`** — fetches the app's own `pubspec.yaml` version and `setState`s `_frontendVersion`, shown as `v1.0.0` near the bottom. Runs independently of the fetch sequence.
- **`_waitForUpdateDialogResolved()`** — returns immediately if [[../../_Shared/frontend/update_checker|update_checker]]'s `updateSeverityNotifier` is already `null`/`none`; otherwise attaches a listener and completes only once it goes back to `none`.
- **`_RippleRing`** / **`_MapGridPainter`** — decorative widgets.

## Dependencies

- Called by [[main]] (`RootApp._showSplash = true`), which supplies only `onComplete`
- [[../../_Shared/frontend/app_router|app_router]] — `initialRouteProvider`, set directly from here
- [[../../features/auth/auth_routes|auth_routes]] — `AuthRoutes.home`, `AuthRoutes.login`
- [[../../_Shared/frontend/app_version_service|app_version_service]] — frontend version label, and `fetchStartupInfo()`
- [[../../_Shared/frontend/update_checker|update_checker]] — `updateSeverityNotifier`, polled by `_waitForUpdateDialogResolved()`
- [[../../_Shared/frontend/update_dialog|update_dialog]] — the `UpdateOverlay` splash effectively waits to be dismissed (rendered separately by [[main|RootApp]])

## Notes

**History of the location gating (added, then removed):** an earlier iteration had splash check device location/permission *before* the fetch, blocking entry on denial with an in-place banner (mirroring the fetch-error banner's shape). That was a deliberate product decision reversed shortly after: **the app must never block entry on location** — location is only a non-blocking reminder on home ([[../../04_Home/frontend/home_screen|home_screen]]'s `_LocationOffBanner`) and a hard requirement on the map ([[../../06_Map/frontend/map_tab|map_tab]]'s `_LocationRequiredGate`). All location code was stripped back out of this file; see [[../../_Shared/frontend/location_status_service|location_status_service]] for where that logic now lives, and [[../../02_LocationPermission/frontend/location_gate|location_gate (removed)]] for the standalone gate widget this superseded even earlier.

There is no longer a separate `StartupGate` either — see [[startup_gate|startup_gate (removed)]]. That responsibility was folded into this file before the location experiment; the fetch/retry loop described above is what remains, self-contained, with no location involvement at all.

`ShaderMask` applies a white→cyan gradient over the "TrackMate" text. The three ripple rings are offset by 25% each so they appear as staggered expanding pulses.
