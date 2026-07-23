---
title: Release.md
type: file
---

# Release.md

## Purpose
How TrackMate ships: Android app distribution (Play Store internal testing track) and backend deployment (EC2). Not tied to a single feature — covers cross-cutting release process.

## App identity & signing
- `applicationId`/`namespace`: `com.trackmate.app` ([build.gradle.kts](../../Client/trackmate/android/app/build.gradle.kts)) — permanent once published, cannot change later.
- Release builds are signed with an upload keystore read from `android/key.properties` (gitignored). Template: [key.properties.example](../../Client/trackmate/android/key.properties.example). Falls back to debug signing if `key.properties` is absent, so `flutter run --release` keeps working before the keystore exists.
- **Google Sign-In is coupled to package name + signing certificate SHA-1**, registered as an Android OAuth client in Google Cloud Console (reflected in `android/app/google-services.json`, gitignored). Any `applicationId` change or new signing key (debug → upload keystore) requires adding a matching Android OAuth client entry in Google Cloud Console, then re-downloading `google-services.json` — otherwise Google Sign-In fails with a developer-error on that build. See [[03_Entry/frontend/google_sign_in_provider|google_sign_in_provider]].

## Versioning
- `pubspec.yaml` `version: X.Y.Z+N` — `X.Y.Z` is semantic (`MAJOR.MINOR.PATCH`), `N` is the Android `versionCode` and must strictly increase on every Play Console upload.
- Bump PATCH for fixes, MINOR for features, MAJOR for breaking changes; always bump `+N`.
- Backend has its own independent `<Version>X.Y.Z</Version>` in [TrackMate.Api.csproj](../../Api/TrackMate.Api/TrackMate.Api.csproj), read at runtime by [[backend/AppController|AppController]] via `AssemblyInformationalVersionAttribute` reflection. `<IncludeSourceRevisionInInformationalVersion>false</IncludeSourceRevisionInInformationalVersion>` sits next to it — without that flag the .NET SDK appends the git commit hash to the informational version whenever `.git` is present, which would otherwise leak into the public `/api/app/version` response.
- **Convention**: only bump the backend's MAJOR/MINOR component when the *app* needs updating (see next section); routine backend-only deploys should only move the build/patch component so they don't spuriously prompt every client to update.

## Version display & update-check mechanism
The splash screen ([[../01_Startup/frontend/splash_screen|splash_screen]]) shows the app's own `pubspec.yaml` version (via [[frontend/app_version_service|app_version_service]]) — not the backend's, since the two release independently.

Separately, on every cold start [[../01_Startup/frontend/main|main.dart]]'s `RootApp` kicks off [[frontend/app_version_service|app_version_service]]`.fetchStartupInfo()` **immediately in `initState`** — in parallel with the splash animation and the location-permission gate, not after them — sending the stored JWT as `Authorization: Bearer <token>` if present. The backend ([[backend/AppController|AppController]]) returns both the version and a server-confirmed `isAuthenticated` (from `User.Identity.IsAuthenticated`, populated by the standard JWT pipeline regardless of the endpoint being anonymous). The two results feed two independent things:
- **Version** → compared at **major.minor granularity only** ([[frontend/update_checker|update_checker]]`.compareVersions()`) and written to `updateSeverityNotifier`:
  - Backend MAJOR ahead → `UpdateSeverity.major` → **forced** prompt, no dismiss button, stays up until the user updates.
  - Backend MINOR ahead (same MAJOR) → `UpdateSeverity.minor` → **dismissible** nudge ("Later"/"Update").
  - Otherwise → no prompt.
- **`isAuthenticated`** → consumed by [[../01_Startup/frontend/startup_gate|startup_gate]] to set [[frontend/app_router|app_router]]'s `initialRouteProvider` to home or login *before* `App()`/GoRouter first mounts — avoiding a login-screen flash for an already-authenticated cold start. `App()`'s own `authStateProvider`/redirect guard (client-side JWT check + silent refresh) remains the ongoing authority afterward; this only shapes the very first frame.

**Stale note (superseded):** the paragraph below describes an earlier Play Store deep-link design. Current code path — see [[frontend/update_dialog|update_dialog]] / [[frontend/update_downloader|update_downloader]] / [[frontend/api_constants|api_constants]] — downloads and installs the APK directly via `ApiConstants.apkDownloadUrl` (`https://trackmate.ttzs.live/downloads/app-release.apk`, a static file nginx serves straight off disk, not through the dotnet app), since the app isn't currently published on Play Store. `url_launcher` opening the Play Store listing was the original mechanism before that switch.

The prompt ([[frontend/update_dialog|update_dialog]]'s `UpdateOverlay`) opens the Play Store listing (`market://details?id=com.trackmate.app`, falling back to the web URL) rather than shipping an APK directly — this is the mechanism referenced below in "Backend release process" as *not* needing a custom version-check endpoint for the update-notification itself; this endpoint/prompt exists only to proactively nudge users who haven't received Play Store's own auto-update yet, not to replace Play Store as the delivery mechanism.

**Implementation note — do not render this as a pushed `Route`/`showDialog`.** The first attempt did exactly that on GoRouter's root `Navigator` and the dialog opened and closed within the same frame: GoRouter's auth `redirect` reconciles the Navigator's declarative page stack on every auth-state change, popping any imperatively-pushed route (including a `showDialog` result) that isn't part of that declarative stack. The fix renders `UpdateOverlay` as a permanent `Stack` sibling — but not merely inside `App()`'s `MaterialApp.router` builder as originally landed. That first version worked but only showed the overlay *after* GoRouter had already picked a route, so a user could sit through the entire splash animation without seeing a pending update. `UpdateOverlay` now lives one level higher, in [[../01_Startup/frontend/main|main.dart]]'s `RootApp`: a single persistent `MaterialApp` wraps *every* startup phase (splash, location gate, startup gate, and `App`) plus `UpdateOverlay` as a `Stack` sibling, driven by the same plain `ValueNotifier` (`updateSeverityNotifier`). Since the fetch that sets that notifier now starts at boot instead of after splash, and the overlay can render over any phase instead of just the routed app, the dialog can appear as early as the splash screen — while still being immune to GoRouter's page reconciliation, since it was never a route in either version.

`url_launcher`'s Play Store deep link requires `<queries>` entries for the `market` and `https` schemes in [AndroidManifest.xml](../../Client/trackmate/android/app/src/main/AndroidManifest.xml) (Android 11+ package visibility) — without them `canLaunchUrl`/`launchUrl` silently fail to resolve the intent.

## Android release process (Play Store internal testing)
1. Bump `version` in `pubspec.yaml`.
2. `flutter build appbundle` → produces `build/app/outputs/bundle/release/app-release.aab`.
3. Play Console → app → Testing → Internal testing → create/select release → upload the `.aab`.
4. Add testers by email (or a Google Group) on the Internal testing page; share the opt-in link once.
5. Testers already opted in get the update automatically through the Play Store — no manual APK distribution needed.

Play Console account creation, app registration, and the OAuth client / google-services.json steps above are manual console actions — not automatable from this repo.

## Raw APK sideload process (current primary distribution)
Since the app isn't currently published on Play Store, sideload APK is the actual live distribution path (see stale-note above) — handled by the `build-release-apk` skill:
1. `flutter build apk --target-platform android-arm64 --dart-define=API_BASE_URL=https://trackmate.ttzs.live` → `build/app/outputs/flutter-apk/app-release.apk` (~20MB; `--target-platform` is required to actually shrink the build, `abiFilters` alone does not).
2. `scp` the **original** `app-release.apk` (not a renamed copy) to `oracle:/var/www/trackmate-downloads/app-release.apk` — nginx serves this fixed path/filename directly, so the public URL (`ApiConstants.apkDownloadUrl`) never needs a code change between releases.
3. In-app update flow ([[frontend/update_downloader|update_downloader]]) picks up the new file next time a client's version check trips.

### Release log
- **2026-07-24** — v2.2.0+6 (bumped from 2.1.0+5 via `update-version` skill). Built raw APK (arm64, signed with real upload keystore — `key.properties` present), pointed at prod API `https://trackmate.ttzs.live`, uploaded to `oracle:/var/www/trackmate-downloads/app-release.apk`. No source files changed as part of the build itself.
- **2026-07-24** — v2.3.0+7. Built raw APK (arm64, signed with real upload keystore — `key.properties` present, no signing-key change), pointed at prod API `https://trackmate.ttzs.live`, uploaded to `oracle:/var/www/trackmate-downloads/app-release.apk`. No source files changed as part of the build itself.

## Backend release process (Oracle Cloud VM)
- Infra: single Oracle Cloud VM (`130.210.41.6`), Ubuntu, nginx as reverse proxy + TLS terminator (Let's Encrypt via certbot) in front of Kestrel. Same VM also hosts an unrelated app (`knowledgehub-api`, port 5000, its own systemd unit + nginx site) — TrackMate is a sibling service, not a dedicated box.
- Domain: `trackmate.ttzs.live` → nginx `server` block at `/etc/nginx/sites-available/trackmate-api` (symlinked into `sites-enabled/`), `proxy_pass`ing to `127.0.0.1:5001`. Port 5001 chosen to avoid colliding with knowledgehub's 5000.
- Process management: systemd unit `/etc/systemd/system/trackmate-api.service` — `Type=simple`, runs `/usr/bin/dotnet /home/ubuntu/trackmate-api/TrackMate.Api.dll`, `WorkingDirectory=/home/ubuntu/trackmate-api`, `Restart=on-failure`. Framework-dependent publish (not self-contained) — VM needs the matching ASP.NET Core runtime installed (`dotnet --list-runtimes` to check before deploying a new target framework).
- Secrets: `EnvironmentFile=/etc/trackmate-api.env` (mode 600, owned by the service user) supplies `ASPNETCORE_ENVIRONMENT`, `ASPNETCORE_URLS=http://127.0.0.1:5001`, `MongoDB__ConnectionString`/`MongoDB__DatabaseName` (Atlas, not local Mongo), `Jwt__Secret` (generated per-environment — **not** the hardcoded value in `appsettings.json`, which is dev-only and should be treated as compromised since it's committed to git), and `Google__WebClientId`. Double-underscore keys map to nested `appsettings.json` sections via .NET's built-in environment-variable config provider — no code changes needed to support this.
- Deploy steps: `dotnet publish -c Release -o <dir>` locally → `scp -r <dir> oracle:/home/ubuntu/trackmate-api` → `sudo systemctl restart trackmate-api.service` on the VM. No CI/CD; fully manual.
- Distribution still goes through Play Store — Play's own update mechanism is the actual delivery path; the backend only needs to stay compatible with whatever client versions are still in the field. The `/api/app/version` endpoint and update prompt (above) are a *supplementary* nudge for users who haven't picked up Play's auto-update yet, not a replacement for it.
- If a backend deploy also requires clients to update (breaking API change, new required client feature), bump the backend csproj's MAJOR or MINOR `<Version>` component as part of that deploy so the update prompt fires; otherwise leave it unchanged.

### Deploy log
- **2026-07-24** — v2.2.0 deployed via `deploy-api` skill: `dotnet publish` → `scp` to `oracle:/home/ubuntu/trackmate-api/` → `systemctl restart trackmate-api.service`. Ships the new `POST /api/app/authenticate` endpoint (server-side startup auth decision — see [[backend/AppController|AppController]], [[backend/AuthService|AuthService]]) and chat read-receipts/delivery-ticks (`ChatHub.AckDelivered`, `MessagesRead` broadcast — see [[../05_Conversation/backend/ChatHub|ChatHub]]). Verified live via `curl https://trackmate.ttzs.live/api/app/version` → `{"version":"2.2.0"}`, matching the deployed csproj version.
