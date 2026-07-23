---
title: AppController.cs
type: file
cs_path: TrackMate.Api/Controllers/AppController.cs
---

# AppController.cs

## Purpose

Two jobs: expose the backend's own build version, and — since June 2026 — resolve the app's startup auth decision (`GET /api/app/version` used to do both; that got split so the deploy-api skill's version probe stays payload-free and unauthenticated). Depends on [[IAuthService|IAuthService]] now, so no longer a pure reflection-only controller.

## Key Endpoints

**`GET /api/app/version`** — no auth, no payload, public. Reads `AssemblyInformationalVersionAttribute` off `Assembly.GetExecutingAssembly()` via reflection and returns `{ "version": "1.0.0" }`. `version` falls back to `"unknown"` if the attribute is missing. This is the **only** consumer-facing use left: the `deploy-api` skill curls it post-deploy to confirm the restarted service picked up the right binaries. The app itself no longer calls this endpoint.

**`POST /api/app/authenticate`** — no `[Authorize]` (the access token may be expired — that's the point). Reads the access token manually off the raw `Authorization: Bearer <token>` header (can't use `[Authorize]`/`ControllerBase.User` here since an expired token must still reach the handler instead of being rejected upstream) and a `refreshToken` from the `AuthenticateRequest` body. Calls `IAuthService.AuthenticateAsync(accessToken, refreshToken)`, which:
1. Validates the access token (`ITokenService.ValidateAccessToken`) — if still valid, `isAuthenticated = true`, no token rotation.
2. If invalid/expired, falls back to `RefreshTokenAsync(refreshToken)` — success rotates both tokens; failure (missing/revoked/expired refresh token) → `isAuthenticated = false`.

Returns `{ version, isAuthenticated, accessToken, refreshToken }` — `accessToken`/`refreshToken` are only non-null when rotation happened. This is now the **single source of truth** for whether the client lands on home or login: [[app_version_service|app_version_service]]'s `fetchStartupInfo()` calls this from [[../../01_Startup/frontend/splash_screen|splash_screen]] before `App()`/the router ever mounts — see [[../../_Shared/frontend/app_router|app_router]]'s `initialRouteProvider` for how the decision gets threaded through, and [[../../03_Entry/frontend/auth_provider|auth_provider]] for why `authStateProvider` no longer re-derives this itself (it used to independently decode+refresh on a stale/expired token, racing this endpoint and causing a brief login-screen flash before redirecting to home).

## Notes

The version string comes from `<Version>` in [TrackMate.Api.csproj](../../../Api/TrackMate.Api/TrackMate.Api.csproj) at build time. `<IncludeSourceRevisionInInformationalVersion>false</IncludeSourceRevisionInInformationalVersion>` is set alongside it — without that, the .NET SDK auto-appends the git commit hash to `InformationalVersion` (e.g. `1.0.0+8fab362...`) whenever a `.git` folder is detected, which would leak into this endpoint's response. See [[../Release|Release]] for the full versioning/update-check story.
