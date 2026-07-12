---
title: AppController.cs
type: file
cs_path: TrackMate.Api/Controllers/AppController.cs
---

# AppController.cs

## Purpose

Exposes the backend's own build version so clients can display it and detect when a newer API has been deployed. No service/interface layer — trivial enough to read `IConfiguration`-equivalent metadata (assembly attributes) directly in the controller.

## Key Endpoint

**`GET /api/app/version`** — no `[Authorize]`, public. Reads `AssemblyInformationalVersionAttribute` off `Assembly.GetExecutingAssembly()` via reflection and returns `{ "version": "1.0.0" }`. Falls back to `"unknown"` if the attribute is missing.

## Notes

The version string comes from `<Version>` in [TrackMate.Api.csproj](../../../Api/TrackMate.Api/TrackMate.Api.csproj) at build time. `<IncludeSourceRevisionInInformationalVersion>false</IncludeSourceRevisionInInformationalVersion>` is set alongside it — without that, the .NET SDK auto-appends the git commit hash to `InformationalVersion` (e.g. `1.0.0+8fab362...`) whenever a `.git` folder is detected, which would leak into this endpoint's response. See [[../Release|Release]] for the full versioning/update-check story and [[app_version_service|app_version_service]] for the Flutter-side consumer.
