---
title: update_dialog.dart
type: file
dart_path: lib/core/widgets/update_dialog.dart
---

# update_dialog.dart

## Purpose

Renders the update prompt and drives an in-app APK download + install (no browser hand-off). The prompt severity (soft/dismissible vs. forced/blocking) comes from [[update_checker]]'s `updateSeverityNotifier`; download/install progress comes from [[update_downloader]]'s `updateDownloadNotifier`.

## Key Class / Functions

- **`UpdateOverlay`** (`StatelessWidget`) — nested `ValueListenableBuilder`s: outer on `updateSeverityNotifier` (severity gate), inner on `updateDownloadNotifier` (download progress). Renders `SizedBox.shrink()` when severity is `null`/`none`. Otherwise renders `Positioned.fill` (guarantees full-screen tap-blocking regardless of where it sits in the `Stack`) wrapping a `Material(color: black54)` barrier centered on a plain `Dialog` (title, body copy, progress bar, actions) — **not** a pushed `Route`.
  - `UpdateSeverity.minor` → "Later" (clears the notifier, hidden once downloading) + "Update"/"Downloading…"/"Retry" (calls `downloadAndInstallUpdate()`; clears the notifier once `DownloadStatus.done` — tapping either button, or finishing the download, counts as the user's choice). "Later" stays available even once retries are exhausted, so a minor update is never a dead end.
  - `UpdateSeverity.major` → same download button only, no "Later"; the notifier is deliberately never cleared even on `done`, so the overlay stays up until an actual update is installed (next cold start reports a non-major version).
  - While `DownloadStatus.downloading`, a `LinearProgressIndicator` (indeterminate until `progress > 0`) plus a `%` label render below the body copy; `DownloadStatus.error` renders a red "Download failed" line and flips the action button to "Retry".
  - **`exhausted`** = `status == error && attempts >= maxDownloadRetries` (see [[update_downloader]]). When true: error text switches to a permanent "Download failed after N attempts — check your connection and restart the app" message, and the Update/Retry button is hidden entirely. For a forced (major) update this is a genuine dead end by design — no "Later", no button, only a restart can retry — since there was never a way past a major prompt other than installing. For a minor update, "Later" still renders so the user can dismiss and try again another time.
- Actual download/install mechanics live in [[update_downloader]] — this file only renders state and calls `downloadAndInstallUpdate()`.

## Dependencies

- [[update_checker]] — `updateSeverityNotifier`, `UpdateSeverity`
- [[update_downloader]] — `updateDownloadNotifier`, `UpdateDownloadState`, `DownloadStatus`, `downloadAndInstallUpdate()`
- Rendered by [[main|RootApp]] as a permanent `Stack` sibling of whichever startup phase is current (not inside `App()`/`MaterialApp.router` — see [[main]])
- [[../../01_Startup/frontend/splash_screen|splash_screen]] — blocks its own hand-off to `LocationGate`/`StartupGate` until `updateSeverityNotifier` resolves back to `none`, so a minor prompt is guaranteed to close on splash and never carries over onto login/home; a major prompt (which never resolves) parks the whole app on splash indefinitely

## Notes — download flow history

Previously launched `ApiConstants.apkDownloadUrl` directly via `url_launcher` (`LaunchMode.externalApplication`), handing off to the browser/download manager; the user then had to find the downloaded file themselves and tap through Android's install prompt. Replaced with an in-app download (see [[update_downloader]]) so the progress bar and install hand-off both stay inside the app — `url_launcher`'s `<queries>` entry for `https` in AndroidManifest.xml is now vestigial for this flow (no longer launched here) but harmless to leave. Before that, this same spot launched a `market://` Play Store deep link with an `https://play.google.com/...` fallback — replaced when the team decided not to publish on Play Store for now, in favor of self-hosting the APK on the same nginx box (see [[../../_Shared/Release|Release]]).

## Notes — why this isn't a `showDialog`/pushed `Route`

The original implementation pushed this as a `showDialog()` route on GoRouter's root `Navigator`. It opened and closed within the same frame: GoRouter's `redirect` (the login→home auth check) reconciles the Navigator's declarative `pages` list on every auth state change, and that reconciliation popped the imperatively-pushed dialog route before the user ever saw it — a known GoRouter/`showDialog` interaction gotcha, not a logic bug in the dialog itself.

Fix: render `UpdateOverlay` as a permanent `Stack` sibling of the routed content via `MaterialApp.router`'s `builder`, driven by a plain `ValueNotifier` instead of route state. `Dialog` is just a styled `Material` widget — it doesn't require a `Navigator` ancestor to render — so this works fine sitting outside GoRouter's tree entirely, and nothing GoRouter does to its own page stack can dismiss it.

No `PopScope`/back-button interception is used for the forced case — since the overlay isn't inside a `Route`, `PopScope` has no `ModalRoute` to hook into. The block is purely visual/gesture (the opaque barrier covers and captures taps over the whole screen); verified on-device that pressing the Android back button does not dismiss it.
