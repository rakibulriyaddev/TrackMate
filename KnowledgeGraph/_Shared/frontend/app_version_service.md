---
title: app_version_service.dart
type: file
dart_path: lib/core/services/app_version_service.dart
---

# app_version_service.dart

## Purpose

Resolves "what version am I running" plus "is my session still good" in one round trip — the frontend's own `pubspec.yaml` version, the backend's deployed assembly version, and a server-confirmed, possibly-refreshed auth status — since frontend/backend versions release independently (Play Store cadence vs. backend deploy cadence) and the auth check benefits from being combined with a call the app already makes on every cold start. This is the **only** place the app decides "is my token still good, and if not, can the refresh token save it" — see [[../../03_Entry/frontend/auth_provider|auth_provider]] for why `authStateProvider` no longer duplicates this check.

## Key Class

**`AppVersionService`**

| Method | Description |
|--------|-------------|
| `getFrontendVersion()` | Returns `PackageInfo.fromPlatform().version` (e.g. `"1.0.0"`) — no build number suffix. |
| `fetchStartupInfo()` | Reads the stored access token *and* refresh token (`ApiConstants.tokenStorageKey`/`refreshTokenStorageKey`, same `FlutterSecureStorage` keys [[../../features/auth/data/auth_repository\|auth_repository]] uses), sends the access token as `Authorization: Bearer <token>` and the refresh token in the body of `POST` [[../../../../Api/TrackMate.Api/Controllers/AppController\|api/app/authenticate]]. The backend validates the access token and, if it's expired, rotates via the refresh token — so this call can come back `isAuthenticated: true` with brand-new tokens even when the stored access token had expired hours ago. If `isAuthenticated` and new tokens came back, writes them straight to secure storage (no round-trip through `auth_repository`). If `!isAuthenticated`, clears all 4 stored auth keys (mirrors `auth_repository._clearStoredTokens`) so a stale, un-refreshable session doesn't linger. Returns a `({String version, bool isAuthenticated})` record. **Throws on any failure** (offline, timeout, bad response) — a real server response is mandatory before the app can decide home vs. login. Callers (see [[../../01_Startup/frontend/splash_screen\|splash_screen]]) must catch and surface a retry state instead of guessing the route. |

## Dependencies

- [[api_constants]] — `ApiConstants.authenticatePath`, `ApiConstants.baseUrl`, and all 4 storage keys
- `package_info_plus` — reads the installed app's own version
- `flutter_secure_storage` — reads the stored tokens, writes rotated ones or clears them
- Used by [[../../01_Startup/frontend/splash_screen|splash_screen]] (frontend version for display, plus both halves of `fetchStartupInfo()` — one drives [[update_checker]], the other seeds [[app_router]]'s `initialRouteProvider` directly) and [[../../01_Startup/frontend/main|main]] (`RootApp`, kicks off the shared future)

## Notes

Deliberately has no knowledge of `UpdateSeverity`/comparison logic — that lives in [[update_checker]] so this service stays a pure "fetch version + auth status" concern. `getBackendVersion()` (backend version only, no auth) was replaced by `fetchStartupInfo()` — there is no longer a separate version-only call for the app's own use (`api/app/version` still exists standalone, but only the `deploy-api` skill hits it now).

Previously fell back to `(version: 'unknown', isAuthenticated: false)` on failure so the app would always land somewhere. That silently routed to login whenever the backend was merely unreachable (not actually logged out) — changed so a real response is mandatory; see [[../../01_Startup/frontend/splash_screen|splash_screen]] for the retry banner that now handles the failure case in place, on the same screen (a separate `startup_gate` widget used to own this — since removed).

This class has its own private `Dio`/`FlutterSecureStorage` instances rather than reusing [[../../features/auth/data/auth_repository|auth_repository]]'s — pre-existing pattern, kept as-is when `authenticate` replaced the old `version`-only call; it duplicates `_clearStoredTokens`'-equivalent logic inline rather than depending on the repository.
