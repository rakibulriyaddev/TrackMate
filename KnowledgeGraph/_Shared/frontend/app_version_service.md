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
| `fetchStartupInfo()` | Reads the stored JWT (`ApiConstants.tokenStorageKey`, same `FlutterSecureStorage` key [[../../features/auth/data/auth_repository\|auth_repository]] uses) and, if present, attaches it as `Authorization: Bearer <token>` on `GET` [[../../../../Api/TrackMate.Api/Controllers/AppController\|api/app/version]]. Returns a `({String version, bool isAuthenticated})` record. **Throws on any failure** (offline, timeout, bad response) — a real server response is mandatory before the app can decide home vs. login, so this no longer swallows errors into a default. Callers (see [[../../01_Startup/frontend/splash_screen\|splash_screen]]) must catch and surface a retry state instead of guessing the route. |

## Dependencies

- [[api_constants]] — `ApiConstants.appVersionPath`, `ApiConstants.baseUrl`, `ApiConstants.tokenStorageKey`
- `package_info_plus` — reads the installed app's own version
- `flutter_secure_storage` — reads the stored access token
- Used by [[../../01_Startup/frontend/splash_screen|splash_screen]] (frontend version for display, plus both halves of `fetchStartupInfo()` — one drives [[update_checker]], the other seeds [[app_router]]'s `initialRouteProvider` directly) and [[../../01_Startup/frontend/main|main]] (`RootApp`, kicks off the shared future)

## Notes

Deliberately has no knowledge of `UpdateSeverity`/comparison logic — that lives in [[update_checker]] so this service stays a pure "fetch version + auth status" concern. `getBackendVersion()` (backend version only, no auth) was replaced by `fetchStartupInfo()` — there is no longer a separate version-only call.

Previously fell back to `(version: 'unknown', isAuthenticated: false)` on failure so the app would always land somewhere. That silently routed to login whenever the backend was merely unreachable (not actually logged out) — changed so a real response is mandatory; see [[../../01_Startup/frontend/splash_screen|splash_screen]] for the retry banner that now handles the failure case in place, on the same screen (a separate `startup_gate` widget used to own this — since removed).
