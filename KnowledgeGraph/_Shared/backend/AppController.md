---
title: AppController.cs
type: file
cs_path: TrackMate.Api/Controllers/AppController.cs
---

# AppController.cs

## Purpose

Exposes the backend's own build version so clients can display it and detect when a newer API has been deployed. No service/interface layer — trivial enough to read `IConfiguration`-equivalent metadata (assembly attributes) directly in the controller.

## Key Endpoint

**`GET /api/app/version`** — no `[Authorize]`, public. Reads `AssemblyInformationalVersionAttribute` off `Assembly.GetExecutingAssembly()` via reflection and returns `{ "version": "1.0.0", "isAuthenticated": true }`. `version` falls back to `"unknown"` if the attribute is missing.

`isAuthenticated` is simply `User.Identity?.IsAuthenticated == true` — no manual JWT parsing. `UseAuthentication()` runs ahead of every request regardless of whether the endpoint requires `[Authorize]`, so `ControllerBase.User` is already populated (or not) by the standard JWT bearer pipeline by the time this action runs: a valid `Authorization: Bearer <token>` header → `true`; missing, malformed, expired, or wrong-signature token → `false`. This lets the client fold "is my session still good?" into the same request as the version check, sent from [[app_version_service|app_version_service]]'s `fetchStartupInfo()`.

## Notes

The version string comes from `<Version>` in [TrackMate.Api.csproj](../../../Api/TrackMate.Api/TrackMate.Api.csproj) at build time. `<IncludeSourceRevisionInInformationalVersion>false</IncludeSourceRevisionInInformationalVersion>` is set alongside it — without that, the .NET SDK auto-appends the git commit hash to `InformationalVersion` (e.g. `1.0.0+8fab362...`) whenever a `.git` folder is detected, which would leak into this endpoint's response. See [[../Release|Release]] for the full versioning/update-check story and [[app_version_service|app_version_service]] for the Flutter-side consumer.
