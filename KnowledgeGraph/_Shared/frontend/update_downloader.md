---
title: update_downloader.dart
type: file
dart_path: lib/core/services/update_downloader.dart
---

# update_downloader.dart

## Purpose

Downloads the update APK in-app (instead of handing off to the browser/download manager) and hands the finished file to Android's package installer. Exists so the user never leaves the current screen mid-update — only the final "install unknown app" system prompt is unavoidable.

## Key Class / Functions

- **`DownloadStatus`** (`enum`) — `idle | downloading | done | error`.
- **`maxDownloadRetries`** (`const int`, `3`) — cap on consecutive failed attempts; [[update_dialog]] stops offering "Retry" once reached.
- **`UpdateDownloadState`** — immutable `{status, progress, attempts}`. `attempts` counts consecutive failures and survives across calls (not reset on a fresh `downloadAndInstallUpdate()` invocation, only implicitly moot once a download succeeds since the overlay clears/moves on).
- **`updateDownloadNotifier`** — module-level `ValueNotifier<UpdateDownloadState>`, read by [[update_dialog]]'s `UpdateOverlay` to drive the progress bar/button label.
- **`downloadAndInstallUpdate()`** —
  1. Captures `priorAttempts` from the current notifier value before doing anything else.
  2. Guards against a second concurrent call while already `downloading`.
  3. `Dio().download(ApiConstants.apkDownloadUrl, <tempDir>/trackmate-update.apk, onReceiveProgress: ...)` — progress fraction pushed into `updateDownloadNotifier` on every callback.
  4. On success, `OpenFilex.open(path)` — hands off to the system package installer (the one point where Android requires leaving the app; no in-app APK install API exists). The `OpenResult` is checked: only `result.type == ResultType.done` marks the download `done`; anything else (`permissionDenied`, `noAppToOpen`, `fileNotFound`, `error`, ...) throws instead. `OpenFilex.open()` does not throw on its own for these cases — before this check, a failed handoff (e.g. "install unknown apps" not granted for the app) still flipped status to `done`, so the overlay silently dismissed to the home screen with the APK never installed and no error shown.
  5. Any exception (download failure or the `OpenResult` check above) sets status to `error` and `attempts: priorAttempts + 1`. Caller (`update_dialog.dart`) shows "Retry" until `attempts >= maxDownloadRetries`, then shows a permanent failure message instead.

## Dependencies

- [[api_constants]] — `ApiConstants.apkDownloadUrl`
- [[update_dialog]] — sole consumer of `updateDownloadNotifier`/`UpdateDownloadState`; drives the "Update"/"Downloading…"/"Retry" button and the `LinearProgressIndicator`
- `dio` — plain `Dio()` instance, separate from the shared JWT-interceptor Dio chain (this is an unauthenticated public download, no token needed)
- `path_provider` — `getTemporaryDirectory()` for the APK's scratch location
- `open_filex` — launches the system installer on the downloaded file
- [AndroidManifest.xml](../../../Client/trackmate/android/app/src/main/AndroidManifest.xml) — `android.permission.REQUEST_INSTALL_PACKAGES` required for `open_filex` to trigger the package installer on Android 8+; without it the OS silently blocks the install intent

## Notes

Downloads to the temp directory, not permanent storage — the APK is disposable once installed and OS-managed temp cleanup reclaims it, no manual delete needed.

This replaces the previous flow in [[update_dialog]] where `url_launcher` opened `ApiConstants.apkDownloadUrl` directly in the browser and the user had to find the downloaded file themselves.
