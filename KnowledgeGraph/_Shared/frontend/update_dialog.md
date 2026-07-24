---
title: update_dialog.dart
type: file
dart_path: lib/core/widgets/update_dialog.dart
---

# update_dialog.dart

## Purpose

Renders the update prompt and drives an in-app APK download + install (no browser hand-off). Both `UpdateSeverity` values are forced/blocking — no soft path. Severity comes from [[update_checker]]'s `updateSeverityNotifier`; download/install progress comes from [[update_downloader]]'s `updateDownloadNotifier`.

## Key Class / Functions

- **`UpdateOverlay`** (`StatelessWidget`) — nested `ValueListenableBuilder`s: outer on `updateSeverityNotifier` (severity gate), inner on `updateDownloadNotifier` (download progress). Renders `SizedBox.shrink()` when severity is `null`/`none`. Otherwise renders `Positioned.fill` (guarantees full-screen tap-blocking regardless of where it sits in the `Stack`) wrapping a `Material(color: black54)` barrier centered on a plain `Dialog` (title, body copy, progress bar, actions) — **not** a pushed `Route`.
  - `UpdateSeverity.minor` and `UpdateSeverity.major` are both forced now: same "Update"/"Downloading…"/"Retry" button only, no "Later". The notifier is deliberately never cleared even on `DownloadStatus.done`, so the overlay stays up for either severity until an actual update is installed (next cold start reports a version that no longer trips `compareVersions`). Prior to this change, minor had a dismissible "Later" path — removed per product decision: every flagged update, major or minor, now blocks entry until installed.
  - While `DownloadStatus.downloading`, a `LinearProgressIndicator` (indeterminate until `progress > 0`) plus a `%` label render below the body copy; `DownloadStatus.error` renders a red "Download failed" line and flips the action button to "Retry".
  - **`exhausted`** = `status == error && attempts >= maxDownloadRetries` (see [[update_downloader]]). When true: error text switches to a permanent "Download failed after N attempts — check your connection and restart the app" message, and the Update/Retry button is hidden entirely — a genuine dead end by design for both severities now, since there is no "Later" for either; only a restart can retry.
- Actual download/install mechanics live in [[update_downloader]] — this file only renders state and calls `downloadAndInstallUpdate()`.

## Dependencies

- [[update_checker]] — `updateSeverityNotifier`, `UpdateSeverity`
- [[update_downloader]] — `updateDownloadNotifier`, `UpdateDownloadState`, `DownloadStatus`, `downloadAndInstallUpdate()`
- Rendered by [[main|RootApp]] as a permanent `Stack` sibling of whichever startup phase is current (not inside `App()`/`MaterialApp.router` — see [[main]])
- [[../../01_Startup/frontend/splash_screen|splash_screen]] — blocks its own hand-off to `LocationGate`/`StartupGate` until `updateSeverityNotifier` resolves back to `none`; since neither severity resolves on its own anymore, any flagged update (minor or major) parks the whole app on splash until installed

## Notes — download flow history

Previously launched `ApiConstants.apkDownloadUrl` directly via `url_launcher` (`LaunchMode.externalApplication`), handing off to the browser/download manager; the user then had to find the downloaded file themselves and tap through Android's install prompt. Replaced with an in-app download (see [[update_downloader]]) so the progress bar and install hand-off both stay inside the app — `url_launcher`'s `<queries>` entry for `https` in AndroidManifest.xml is now vestigial for this flow (no longer launched here) but harmless to leave. Before that, this same spot launched a `market://` Play Store deep link with an `https://play.google.com/...` fallback — replaced when the team decided not to publish on Play Store for now, in favor of self-hosting the APK on the same nginx box (see [[../../_Shared/Release|Release]]).

## Notes — why this isn't a `showDialog`/pushed `Route`

The original implementation pushed this as a `showDialog()` route on GoRouter's root `Navigator`. It opened and closed within the same frame: GoRouter's `redirect` (the login→home auth check) reconciles the Navigator's declarative `pages` list on every auth state change, and that reconciliation popped the imperatively-pushed dialog route before the user ever saw it — a known GoRouter/`showDialog` interaction gotcha, not a logic bug in the dialog itself.

Fix: render `UpdateOverlay` as a permanent `Stack` sibling of the routed content via `MaterialApp.router`'s `builder`, driven by a plain `ValueNotifier` instead of route state. `Dialog` is just a styled `Material` widget — it doesn't require a `Navigator` ancestor to render — so this works fine sitting outside GoRouter's tree entirely, and nothing GoRouter does to its own page stack can dismiss it.

No `PopScope`/back-button interception is used for the forced case — since the overlay isn't inside a `Route`, `PopScope` has no `ModalRoute` to hook into. The block is purely visual/gesture (the opaque barrier covers and captures taps over the whole screen); verified on-device that pressing the Android back button does not dismiss it.

## Notes — entry-point bypass audit (stale version reaching login/home)

Audited whether a stale-version session can ever reach login/home without tripping the overlay:

- Single Android `Activity`, single launcher `intent-filter` in `AndroidManifest.xml` — no alternate deep-link entry point into the engine.
- Notification-tap cold start: `PushNotificationService.initialize()` (which drains `getInitialMessage()`) is only called from `home_screen.dart` — i.e. already past the version gate, since `home_screen` only builds after GoRouter has routed there. A killed app opened via notification tap still runs `main()` → `RootApp` → `SplashScreen` first.
- No Flutter state restoration (`RestorationMixin`/`restorationScopeId`) anywhere — every process death is a genuinely fresh `main()` run, `_showSplash = true` by default.
- `SplashScreen._waitForUpdateDialogResolved()` blocks `onComplete()` (the only thing that flips `_showSplash` to `false`) until severity resolves to `none`; since the overlay never self-clears while forced, `App()`/GoRouter/login/home widgets never even get built while stale.

Conclusion: every genuine app open (cold start, notification-tap launch, task-switcher relaunch after a kill) is airtight. The one accepted gap is **not** an entry-point bypass — see [[update_checker]]'s "Known trade-off" note: a process that stays alive across a backend version bump (never killed) keeps running the stale build until the user actually force-closes and reopens it, because version is deliberately only checked at bootstrap, not on resume.
