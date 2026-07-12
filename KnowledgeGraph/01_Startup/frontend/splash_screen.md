---
title: splash_screen.dart
type: file
dart_path: lib/splash_screen.dart
---

# splash_screen.dart

## Purpose

Displays an animated brand splash screen while the app boots. Plays a choreographed sequence of animations then calls `onComplete` so `RootApp` can switch to the main app.

## Key Classes

- **`SplashScreen`** (`StatefulWidget`) — Takes `onComplete: VoidCallback`. Owns all animation controllers.
- **`_SplashScreenState`** — Manages 5 `AnimationController`s:
  | Controller | Effect |
  |---|---|
  | `_pulseController` | Logo icon breathing (repeating scale 1.0→1.12) |
  | `_rippleController` | 3 expanding ring waves (repeating) |
  | `_logoController` | Logo elastic scale-in on entry |
  | `_textController` | Title + subtitle slide/fade in |
  | `_fadeOutController` | Whole screen fades to transparent before `onComplete` |
- **`_startSequence()`** — async chain: logo in (200ms) → ripples → text (800ms) → hold (2 s) → fade out → `onComplete`.
- **`_loadVersions()`** — fetches the app's own `pubspec.yaml` version via [[../../_Shared/frontend/app_version_service|app_version_service]] and `setState`s `_frontendVersion`. Runs independently of `_startSequence()`; renders as `v1.0.0` near the bottom of the screen once resolved. Deliberately shows only the frontend version, not the backend's — see [[../../_Shared/frontend/update_checker|update_checker]] for the separate backend-version comparison used for the update prompt.
- **`_RippleRing`** — draws a single expanding circle border. Opacity fades as `progress → 1`.
- **`_MapGridPainter`** (`CustomPainter`) — subtle grid + diagonal lines + dots as map-texture background.

## Animation Timeline

```
+0 ms   logo scale-in starts
+500ms  ripple waves start
+800ms  title + subtitle slide in
+3000ms fade-out starts (500ms)
+3500ms onComplete() fires
```

## Dependencies

- Called by [[main]] (`RootApp._showSplash = true`)
- [[../../_Shared/frontend/app_version_service|app_version_service]] — frontend version for the on-screen label

## Notes

`ShaderMask` applies a white→cyan gradient over the "TrackMate" text. The three ripple rings are offset by 25% each so they appear as staggered expanding pulses.
