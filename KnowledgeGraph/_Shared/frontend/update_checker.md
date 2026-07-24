---
title: update_checker.dart
type: file
dart_path: lib/core/services/update_checker.dart
---

# update_checker.dart

## Purpose

Decides whether the running app is stale relative to the backend, and holds the resulting state for the UI to react to. Comparison is **major.minor only** — patch/build bumps never trigger a prompt, so routine backend-only deploys don't nag users.

## Key Members

- **`UpdateSeverity`** (`enum`) — `none | minor | major`.
- **`compareVersions({currentVersion, latestVersion})`** — parses each string's major/minor via `_majorMinor` (missing/unparsable parts default to `0`). Returns `major` if the backend's major is ahead, `minor` if same major but backend's minor is ahead, else `none`.
- **`updateSeverityNotifier`** — module-level `ValueNotifier<UpdateSeverity?>`. Set by [[../../01_Startup/frontend/splash_screen|splash_screen.dart]]'s `_fetchStartupInfo()` (splash is the sole startup fetch point; the old `main.dart`-based check has moved here); read by [[update_dialog|update_dialog.dart]]'s `UpdateOverlay`.

## Notes

`updateSeverityNotifier` exists as a bare `ValueNotifier` (not a Riverpod provider) specifically so [[app|app.dart]]'s `UpdateOverlay` can render it as a `Stack` sibling inside `MaterialApp.router`'s `builder` — see [[update_dialog]] for why it must NOT be a pushed `Route`/`showDialog`.

Both `minor` and `major` are now treated as forced/blocking by [[update_dialog]] — there is no skippable path for either severity. `compareVersions` itself is unchanged; only the dialog's dismiss behavior changed.

**Known trade-off — checked only at bootstrap, not on resume.** `compareVersions` runs exactly once per process lifetime, from splash's `_fetchStartupInfo()`. There is deliberately no recheck on `AppLifecycleState.resumed` or on any timer — this was tried (an `_recheckVersion()` hook in `main.dart`'s `RootApp`, first via a no-auth `/api/app/version` probe, then via `fetchStartupInfo()`) and explicitly rejected: no in-app revalidation, version is only ever checked while the app is opening. Consequence: if the backend gets bumped while a session sits in the foreground/background (process alive, not killed), that session keeps running the stale build — on login, home, anywhere — until the user actually kills and reopens the app, which re-runs splash and re-triggers the forced overlay. Every genuine reopen (cold start, notification-tap launch, task-switcher relaunch after kill) is still airtight — see [[update_dialog]]'s bypass audit — this gap is scoped strictly to "app process stayed alive across a version bump."

Version bump policy (per-project convention): only bump `MAJOR`/`MINOR` in the backend's `<Version>` when the **app itself** needs updating (new client-visible feature/breaking change); routine backend deploys should only move the build/patch component so they never trigger this prompt.
