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
- **`updateSeverityNotifier`** — module-level `ValueNotifier<UpdateSeverity?>`. Set once at startup by [[../../01_Startup/frontend/main|main.dart]]'s `_checkForUpdate()`; read by [[update_dialog|update_dialog.dart]]'s `UpdateOverlay`.

## Notes

`updateSeverityNotifier` exists as a bare `ValueNotifier` (not a Riverpod provider) specifically so [[app|app.dart]]'s `UpdateOverlay` can render it as a `Stack` sibling inside `MaterialApp.router`'s `builder` — see [[update_dialog]] for why it must NOT be a pushed `Route`/`showDialog`.

Version bump policy (per-project convention): only bump `MAJOR`/`MINOR` in the backend's `<Version>` when the **app itself** needs updating (new client-visible feature/breaking change); routine backend deploys should only move the build/patch component so they never trigger this prompt.
