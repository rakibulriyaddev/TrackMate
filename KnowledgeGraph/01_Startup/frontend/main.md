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
- **`RootApp`** (`StatefulWidget`) — Owns the `_showSplash` boolean. While `true` it renders a bare `MaterialApp` containing `SplashScreen`. After `onComplete` fires it switches to `LocationGate > App` and fires `_checkForUpdate()`.
- **`_checkForUpdate()`** — fetches the frontend version ([[../../_Shared/frontend/app_version_service|app_version_service]]) and the backend's ([[../../_Shared/frontend/app_version_service|app_version_service]]`.getBackendVersion()`, `null` if unreachable — check is skipped), compares them via [[../../_Shared/frontend/update_checker|update_checker]]`.compareVersions()`, and sets `updateSeverityNotifier.value`. Fire-and-forget — not awaited by `onComplete`.

## Startup Sequence

```
main()
  └─ ProviderScope
       └─ RootApp
            ├─ (showSplash=true)  → SplashScreen
            └─ (showSplash=false) → LocationGate → App
```

1. Native splash is preserved until `addPostFrameCallback` removes it (first real frame).
2. Flutter `SplashScreen` runs its animation (~3 s).
3. After `onComplete`, `LocationGate` checks GPS permission before handing off to `App`.

## Dependencies

- [[splash_screen]] — animated splash widget
- [[location_gate]] — GPS permission gate
- [[app]] — root `MaterialApp.router`
- [[../../_Shared/frontend/app_version_service|app_version_service]], [[../../_Shared/frontend/update_checker|update_checker]] — startup update check

## Notes

`FlutterNativeSplash.preserve/remove` ensures there is no blank frame between native launch image and the Flutter splash animation.
