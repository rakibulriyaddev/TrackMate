---
title: app_version_service.dart
type: file
dart_path: lib/core/services/app_version_service.dart
---

# app_version_service.dart

## Purpose

Resolves "what version am I running" plus "is my session still good" in one round trip — the frontend's own `pubspec.yaml` version, the backend's deployed assembly version, and a server-confirmed auth status — since frontend/backend versions release independently (Play Store cadence vs. backend deploy cadence) and the auth check benefits from being combined with a call the app already makes on every cold start.

## Key Class

**`AppVersionService`**

| Method | Description |
|--------|-------------|
| `getFrontendVersion()` | Returns `PackageInfo.fromPlatform().version` (e.g. `"1.0.0"`) — no build number suffix. |
| `fetchStartupInfo()` | Reads the stored JWT (`ApiConstants.tokenStorageKey`, same `FlutterSecureStorage` key [[../../features/auth/data/auth_repository\|auth_repository]] uses) and, if present, attaches it as `Authorization: Bearer <token>` on `GET` [[../../../../Api/TrackMate.Api/Controllers/AppController\|api/app/version]]. Returns a `({String version, bool isAuthenticated})` record. On any failure (offline, timeout, bad response) falls back to `(version: 'unknown', isAuthenticated: false)` rather than throwing — callers land on login and the existing GoRouter redirect guard still recovers a real session once `authStateProvider` resolves. |

## Dependencies

- [[api_constants]] — `ApiConstants.appVersionPath`, `ApiConstants.baseUrl`, `ApiConstants.tokenStorageKey`
- `package_info_plus` — reads the installed app's own version
- `flutter_secure_storage` — reads the stored access token
- Used by [[../../01_Startup/frontend/splash_screen|splash_screen]] (frontend version only, for display) and [[../../01_Startup/frontend/main|main]] (`RootApp`, both halves of `fetchStartupInfo()` — one drives [[update_checker]], the other seeds [[app_router]]'s `initialRouteProvider` via [[../../01_Startup/frontend/startup_gate|startup_gate]])

## Notes

Deliberately has no knowledge of `UpdateSeverity`/comparison logic — that lives in [[update_checker]] so this service stays a pure "fetch version + auth status" concern. `getBackendVersion()` (backend version only, no auth) was replaced by `fetchStartupInfo()` — there is no longer a separate version-only call.
