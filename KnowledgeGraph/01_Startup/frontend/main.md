---
title: main.dart
type: file
dart_path: lib/main.dart
---

# main.dart

## Purpose

Application entry point. Initialises Flutter bindings, preserves the native splash screen until the first frame renders, wraps the widget tree in Riverpod's `ProviderScope`, sequences the startup screens, and starts the app-lifetime location-awareness monitor.

## Key Classes

- **`main()`** — Calls `WidgetsFlutterBinding.ensureInitialized()`, preserves the native splash via `FlutterNativeSplash.preserve()`, calls `Firebase.initializeApp()` and registers the top-level `firebaseMessagingBackgroundHandler` via `FirebaseMessaging.onBackgroundMessage(...)` (both before `runApp` — Android can deliver an FCM message while the app is fully backgrounded/terminated, invoking the background handler in its own isolate, so it must be registered up front), then runs `ProviderScope > RootApp`.
- **`firebaseMessagingBackgroundHandler`** — top-level function defined in [[../../05_Conversation/frontend/push_notification_service|push_notification_service.dart]], not this file; see that note for what it does. Imported here purely to pass to `FirebaseMessaging.onBackgroundMessage`.
- **`RootApp`** (`StatefulWidget`, `with WidgetsBindingObserver`) — Owns the `_showSplash` boolean. Renders **one persistent `MaterialApp`** for the entire app lifetime — its `home` is a `Stack` of whichever startup phase is current plus [[../../_Shared/frontend/update_dialog|update_dialog]]'s `UpdateOverlay` on top, always. `_phaseContent()` switches between `SplashScreen(onComplete)` (while `_showSplash`) and `App()` (after) — there is no gate widget anywhere in between; [[splash_screen|SplashScreen]] fully self-manages its own fetch/route/retry before ever calling `onComplete`.
- **`initState`** — adds itself as a `WidgetsBindingObserver`, schedules `FlutterNativeSplash.remove()` on the first post-frame callback, and calls [[../../_Shared/frontend/location_status_service|location_status_service]]`.locationStatusMonitor.start()` — this is independent of splash and stays live for the rest of the app's lifetime, since the user can turn location off at any point after reaching home.
- **`didChangeAppLifecycleState`** — on `AppLifecycleState.resumed`, calls `locationStatusMonitor.recheck()`. Permission grants/revokes aren't observable via a stream, so a resume-recheck is the only way to notice them (the GPS-toggle half is already covered live by the monitor's own stream subscription).
- **`dispose`** — removes the lifecycle observer and calls `locationStatusMonitor.dispose()`.

## Startup Sequence

```
main()
  ├─ Firebase.initializeApp() + FirebaseMessaging.onBackgroundMessage(...)   (before runApp)
  └─ ProviderScope
       └─ RootApp  (single MaterialApp, home: Stack[_phaseContent(), UpdateOverlay])
            ├─ (showSplash=true)  → SplashScreen(onComplete)  — owns its own fetch + route decision + retry
            └─ (showSplash=false) → App()

   locationStatusMonitor.start() kicked off in initState — runs for the app's entire lifetime,
   independent of the splash/App phase switch above
```

1. Native splash is preserved until `addPostFrameCallback` removes it (first real frame).
2. `SplashScreen` plays its intro animation (~1.8s), then fetches version+auth in a strictly-ordered, self-contained sequence — see [[splash_screen]] for the full state machine (waiting → success/error, retry loops back through the same states). **Location is not involved at any point in this sequence** — see [[splash_screen]]'s Notes for why.
3. On success, `SplashScreen` sets `initialRouteProvider` itself, blocks on any pending update dialog, fades out, then calls `onComplete` → `_showSplash` flips false → `App()` mounts directly, already routed correctly.
4. On failure, `SplashScreen` shows an in-place soft error banner + persistent retry button and does **not** call `onComplete`.
5. `updateSeverityNotifier` is set the moment the fetch resolves, and `UpdateOverlay` renders immediately as a `Stack` sibling of the entire tree — it only ever gets the chance to render over splash, since nothing proceeds past splash while an update prompt is open.

## Dependencies

- [[splash_screen]] — animated splash; owns its own fetch-await/route-decision/retry state machine entirely
- [[app]] — root `MaterialApp.router` (routing/theme only; no longer owns the update overlay)
- [[../../_Shared/frontend/location_status_service|location_status_service]] — `locationStatusMonitor`, started here and rechecked on every app resume
- [[../../_Shared/frontend/update_checker|update_checker]], [[../../_Shared/frontend/update_dialog|update_dialog]] — startup update check + overlay
- [[../../05_Conversation/frontend/push_notification_service|push_notification_service]] — `firebaseMessagingBackgroundHandler`; `firebase_core`/`firebase_messaging` initialization

## Notes

`FlutterNativeSplash.preserve/remove` ensures there is no blank frame between native launch image and the Flutter splash animation.

The update overlay lives at `RootApp.build`, wrapping every phase as a `Stack` sibling, so it can render over any of them — not just the final routed screen. See [[../../_Shared/Release|Release]] for the full mechanism.

**History:** `RootApp` used to own `_startupInfoFuture`/`_fetchStartupInfo()`/`_retryStartup()` itself and pass them down to both a separate `StartupGate` widget and `SplashScreen`. `StartupGate` was removed first (folded into splash), then the fetch ownership itself was moved fully into `SplashScreen` since nothing else needed it — `RootApp` no longer touches the fetch at all. A `LocationGate` widget also used to wrap `App()` here (blocking on device location before the routed app mounted); that was folded into splash's own gating, and then splash's location gating was itself removed entirely once "location must never block app entry" became the explicit product decision. See [[splash_screen]], [[startup_gate|startup_gate (removed)]], and [[../../02_LocationPermission/frontend/location_gate|location_gate (removed)]].
