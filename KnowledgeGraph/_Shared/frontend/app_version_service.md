---
title: app_version_service.dart
type: file
dart_path: lib/core/services/app_version_service.dart
---

# app_version_service.dart

## Purpose

Resolves both halves of "what version am I running" — the frontend's own `pubspec.yaml` version and the backend's deployed assembly version — since the two are versioned and released independently (Play Store cadence vs. backend deploy cadence).

## Key Class

**`AppVersionService`**

| Method | Description |
|--------|-------------|
| `getFrontendVersion()` | Returns `PackageInfo.fromPlatform().version` (e.g. `"1.0.0"`) — no build number suffix. |
| `getBackendVersion()` | `GET` [[../../../../Api/TrackMate.Api/Controllers/AppController\|api/app/version]] via a dedicated `Dio` instance. Returns `null` (not a thrown exception) if the backend is unreachable — callers must treat that as "skip the check," not an error. |

## Dependencies

- [[api_constants]] — `ApiConstants.appVersionPath`, `ApiConstants.baseUrl`
- `package_info_plus` — reads the installed app's own version
- Used by [[../../01_Startup/frontend/splash_screen|splash_screen]] (frontend version only, for display) and [[../../01_Startup/frontend/main|main]] (both versions, for the update check via [[update_checker]])

## Notes

Deliberately has no knowledge of `UpdateSeverity`/comparison logic — that lives in [[update_checker]] so this service stays a pure "fetch the two version strings" concern.
