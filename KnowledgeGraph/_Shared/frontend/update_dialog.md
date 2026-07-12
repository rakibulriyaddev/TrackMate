---
title: update_dialog.dart
type: file
dart_path: lib/core/widgets/update_dialog.dart
---

# update_dialog.dart

## Purpose

Renders the update prompt and opens the Play Store listing. The prompt severity (soft/dismissible vs. forced/blocking) comes from [[update_checker]]'s `updateSeverityNotifier`.

## Key Class / Functions

- **`UpdateOverlay`** (`StatelessWidget`) — `ValueListenableBuilder<UpdateSeverity?>` on `updateSeverityNotifier`. Renders `SizedBox.shrink()` when `null`/`none`. Otherwise renders `Positioned.fill` (guarantees full-screen tap-blocking regardless of where it sits in the `Stack`) wrapping a `Material(color: black54)` barrier centered on a plain `Dialog` (title, body copy, actions) — **not** a pushed `Route`.
  - `UpdateSeverity.minor` → "Later" (clears the notifier) + "Update" (opens the store **and** clears the notifier — tapping either button counts as the user's choice).
  - `UpdateSeverity.major` → "Update" only; it opens the store but deliberately never clears the notifier, so the overlay stays up until an actual update is installed (next cold start reports a non-major version).
- **`_openPlayStore()`** — launches `market://details?id=com.trackmate.app`, falling back to the `https://play.google.com/store/apps/details?id=...` web URL if the market link fails to resolve (`url_launcher`, `LaunchMode.externalApplication`).

## Dependencies

- [[update_checker]] — `updateSeverityNotifier`, `UpdateSeverity`
- [[api_constants]] — `ApiConstants.playStorePackageName`
- Rendered by [[main|RootApp]] as a permanent `Stack` sibling of whichever startup phase is current (not inside `App()`/`MaterialApp.router` — see [[main]])
- [[../../01_Startup/frontend/splash_screen|splash_screen]] — blocks its own hand-off to `LocationGate`/`StartupGate` until `updateSeverityNotifier` resolves back to `none`, so a minor prompt is guaranteed to close on splash and never carries over onto login/home; a major prompt (which never resolves) parks the whole app on splash indefinitely
- `url_launcher` — requires `<queries>` entries for `market`/`https` schemes in [AndroidManifest.xml](../../../Client/trackmate/android/app/src/main/AndroidManifest.xml) (Android 11+ package visibility) or `canLaunchUrl`/`launchUrl` silently fail to resolve

## Notes — why this isn't a `showDialog`/pushed `Route`

The original implementation pushed this as a `showDialog()` route on GoRouter's root `Navigator`. It opened and closed within the same frame: GoRouter's `redirect` (the login→home auth check) reconciles the Navigator's declarative `pages` list on every auth state change, and that reconciliation popped the imperatively-pushed dialog route before the user ever saw it — a known GoRouter/`showDialog` interaction gotcha, not a logic bug in the dialog itself.

Fix: render `UpdateOverlay` as a permanent `Stack` sibling of the routed content via `MaterialApp.router`'s `builder`, driven by a plain `ValueNotifier` instead of route state. `Dialog` is just a styled `Material` widget — it doesn't require a `Navigator` ancestor to render — so this works fine sitting outside GoRouter's tree entirely, and nothing GoRouter does to its own page stack can dismiss it.

No `PopScope`/back-button interception is used for the forced case — since the overlay isn't inside a `Route`, `PopScope` has no `ModalRoute` to hook into. The block is purely visual/gesture (the opaque barrier covers and captures taps over the whole screen); verified on-device that pressing the Android back button does not dismiss it.
