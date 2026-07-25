# Workflows

How TrackMate ships and how to run it day-to-day. Command-level detail lives in the Claude Code skills listed inline; this doc is the narrative + the "why" behind the process.

## App identity & signing
- `applicationId`/`namespace`: `com.trackmate.app` (`Client/trackmate/android/app/build.gradle.kts`) — permanent once published, cannot change later.
- Release builds are signed with an upload keystore read from `android/key.properties` (gitignored). Template: `android/key.properties.example`. Falls back to debug signing if `key.properties` is absent, so `flutter run --release` keeps working before the keystore exists.
- **Google Sign-In is coupled to package name + signing certificate SHA-1**, registered as an Android OAuth client in Google Cloud Console (reflected in `android/app/google-services.json`, gitignored). Any `applicationId` change or new signing key (debug → upload keystore) requires adding a matching Android OAuth client entry in Google Cloud Console, then re-downloading `google-services.json` — otherwise Google Sign-In fails with a developer-error on that build.

## Versioning
- `pubspec.yaml` `version: X.Y.Z+N` — `X.Y.Z` is semantic (`MAJOR.MINOR.PATCH`), `N` is the Android `versionCode` and must strictly increase on every Play Console upload.
- Bump PATCH for fixes, MINOR for features, MAJOR for breaking changes; always bump `+N`.
- Backend has its own independent `<Version>X.Y.Z</Version>` in `TrackMate.Api.csproj`, read at runtime by `AppController` via `AssemblyInformationalVersionAttribute` reflection. `<IncludeSourceRevisionInInformationalVersion>false</IncludeSourceRevisionInInformationalVersion>` sits next to it — without that flag the .NET SDK appends the git commit hash to the informational version whenever `.git` is present, which would otherwise leak into the public `/api/app/version` response.
- **Convention**: only bump the backend's MAJOR/MINOR component when the *app* needs updating; routine backend-only deploys should only move the build/patch component so they don't spuriously prompt every client to update.
- Use the `update-version` skill to bump both together — never bump `pubspec.yaml` manually mid-build/release (the release skills expect the version to already be set beforehand).

## Version display & update-check mechanism
The splash screen shows the app's own `pubspec.yaml` version (via `app_version_service`) — not the backend's, since the two release independently.

Separately, on every cold start `main.dart`'s `RootApp` kicks off `app_version_service.fetchStartupInfo()` **immediately in `initState`** — in parallel with the splash animation and the location-permission gate, not after them — sending the stored JWT as `Authorization: Bearer <token>` if present. The backend (`AppController`) returns both the version and a server-confirmed `isAuthenticated` (from `User.Identity.IsAuthenticated`, populated by the standard JWT pipeline regardless of the endpoint being anonymous). The two results feed two independent things:
- **Version** → compared at **major.minor granularity only** (`update_checker.compareVersions()`) and written to `updateSeverityNotifier`:
  - Backend MAJOR ahead → `UpdateSeverity.major` → **forced** prompt, no dismiss button, stays up until the user updates.
  - Backend MINOR ahead (same MAJOR) → `UpdateSeverity.minor` → **dismissible** nudge ("Later"/"Update").
  - Otherwise → no prompt.
- **`isAuthenticated`** → consumed by `startup_gate` to set `app_router`'s `initialRouteProvider` to home or login *before* `App()`/GoRouter first mounts — avoiding a login-screen flash for an already-authenticated cold start. `App()`'s own `authStateProvider`/redirect guard (client-side JWT check + silent refresh) remains the ongoing authority afterward; this only shapes the very first frame.

Since the app isn't currently published on Play Store, the in-app prompt (`update_dialog`'s `UpdateOverlay`) downloads and installs the APK directly rather than a Play Store deep link — see `update_downloader`. The URL is built at runtime, not hardcoded: `splash_screen` stashes the backend-reported version in `updateLatestVersionNotifier` alongside `updateSeverityNotifier`, and the downloader passes it through `ApiConstants.apkDownloadUrlForVersion()` to get `https://trackmate.ttzs.live/downloads/trackmate-X.Y.Z.apk` — a static file nginx serves straight off disk via a generic `location /downloads/` alias. `url_launcher`'s Play Store deep link requires `<queries>` entries for the `market` and `https` schemes in `AndroidManifest.xml` (Android 11+ package visibility) if that path is ever re-enabled.

**Implementation note — do not render the update prompt as a pushed `Route`/`showDialog`.** GoRouter's auth `redirect` reconciles the Navigator's declarative page stack on every auth-state change, popping any imperatively-pushed route that isn't part of that declarative stack — a `showDialog` on the root Navigator opens and closes within the same frame. The fix: `UpdateOverlay` is a permanent `Stack` sibling one level above `App()`, in `main.dart`'s `RootApp` — a single persistent `MaterialApp` wraps every startup phase (splash, location gate, startup gate, `App`) plus `UpdateOverlay`, driven by a plain `ValueNotifier` (`updateSeverityNotifier`). This lets the overlay render as early as the splash screen while staying immune to GoRouter's page reconciliation.

## Android release process (Play Store internal testing)
**Not yet the live path** — set up but the app isn't published on Play Store yet; see "Raw APK sideload process" below for what's actually active today.
1. Bump `version` in `pubspec.yaml` (via `update-version` skill).
2. `flutter build appbundle` → produces `build/app/outputs/bundle/release/app-release.aab`.
3. Play Console → app → Testing → Internal testing → create/select release → upload the `.aab`.
4. Add testers by email (or a Google Group) on the Internal testing page; share the opt-in link once.
5. Testers already opted in get the update automatically through the Play Store — no manual APK distribution needed.

Play Console account creation, app registration, and the OAuth client / `google-services.json` steps above are manual console actions — not automatable from this repo.

## Raw APK sideload process (current primary distribution)
Since the app isn't currently published on Play Store, sideload APK is the actual live distribution path — handled by the **`build-release-apk`** skill:
1. `flutter build apk --target-platform android-arm64 --dart-define=API_BASE_URL=https://trackmate.ttzs.live` → `build/app/outputs/flutter-apk/app-release.apk` (~20MB; `--target-platform` is required to actually shrink the build, `abiFilters` alone does not).
2. `scp` the **original** `app-release.apk` (not a renamed copy) to `oracle:/var/www/trackmate-downloads/trackmate-X.Y.Z.apk`, then mirror it over the legacy fixed name (`cp` to `app-release.apk` on the VM) and prune versioned archives beyond the last 3 by mtime (`ls -t trackmate-*.apk | tail -n +4 | xargs -r rm --`).
3. Both files matter: `trackmate-X.Y.Z.apk` is what current-code clients fetch via `ApiConstants.apkDownloadUrlForVersion()`; `app-release.apk` must keep existing and always equal the latest release, because clients built before this versioned scheme still hardcode that fixed name and would otherwise 404 on every future update check. nginx needs no config change either way — `location /downloads/` is a generic `alias`, not a per-file rewrite.
4. In-app update flow (`update_downloader`) picks up the new file next time a client's version check trips.

## Backend release process (Oracle Cloud VM)
Handled by the **`deploy-api`** skill.
- Infra: single Oracle Cloud VM (`130.210.41.6`), Ubuntu, nginx as reverse proxy + TLS terminator (Let's Encrypt via certbot) in front of Kestrel. Same VM also hosts an unrelated app (`knowledgehub-api`, port 5000, its own systemd unit + nginx site) — TrackMate is a sibling service, not a dedicated box.
- Domain: `trackmate.ttzs.live` → nginx `server` block at `/etc/nginx/sites-available/trackmate-api` (symlinked into `sites-enabled/`), `proxy_pass`ing to `127.0.0.1:5001`. Port 5001 chosen to avoid colliding with knowledgehub's 5000.
- Process management: systemd unit `/etc/systemd/system/trackmate-api.service` — `Type=simple`, runs `/usr/bin/dotnet /home/ubuntu/trackmate-api/TrackMate.Api.dll`, `WorkingDirectory=/home/ubuntu/trackmate-api`, `Restart=on-failure`. Framework-dependent publish (not self-contained) — VM needs the matching ASP.NET Core runtime installed (`dotnet --list-runtimes` to check before deploying a new target framework).
- Secrets: `EnvironmentFile=/etc/trackmate-api.env` (mode 600, owned by the service user) supplies `ASPNETCORE_ENVIRONMENT`, `ASPNETCORE_URLS=http://127.0.0.1:5001`, `MongoDB__ConnectionString`/`MongoDB__DatabaseName` (Atlas, not local Mongo), `Jwt__Secret` (generated per-environment — **not** the hardcoded value in `appsettings.json`, which is dev-only and should be treated as compromised since it's committed to git), and `Google__WebClientId`. Double-underscore keys map to nested `appsettings.json` sections via .NET's built-in environment-variable config provider — no code changes needed to support this.
- Deploy steps: `dotnet publish -c Release -o <dir>` locally → `scp -r <dir> oracle:/home/ubuntu/trackmate-api` → `sudo systemctl restart trackmate-api.service` on the VM. No CI/CD; fully manual.
- Distribution still goes through Play Store where applicable — Play's own update mechanism is the actual delivery path; the backend only needs to stay compatible with whatever client versions are still in the field. The `/api/app/version` endpoint and update prompt are a *supplementary* nudge for users who haven't picked up an update yet, not a replacement for it.
- If a backend deploy also requires clients to update (breaking API change, new required client feature), bump the backend csproj's MAJOR or MINOR `<Version>` component as part of that deploy so the update prompt fires; otherwise leave it unchanged.

## Local dev environment
- Local nginx mirrors the Oracle VM shape: nginx `:80` → Kestrel `:5001`, same as prod's `trackmate.ttzs.live` → Kestrel `:5001`. Set up/repair via the **`env-setup-local`** skill.
- Android device over USB: client's `baseUrl` is `http://localhost`, which resolves to the device itself over USB — run `adb reverse tcp:80 tcp:80` after every USB reconnect/reboot (the **`run-adb`** skill does this). Emulator: use `10.0.2.2` instead, no port needed.
- Debug builds permit cleartext HTTP to `localhost`/`10.0.2.2` via `android/app/src/debug/res/xml/network_security_config.xml`; release builds block cleartext (real HTTPS via nginx in prod, see the HTTPS-only decision in [DECISIONS.md](DECISIONS.md)).

## Continuous Integration
`.github/workflows/ci.yml` runs on every push/PR to `main`: backend job (`dotnet restore`/`build` on `Api/TrackMate.slnx`), frontend job (`flutter pub get`, `flutter analyze --no-fatal-infos`, `flutter test`). Gates compile/lint/test only — no deploy automation; shipping stays manual via the `deploy-api`/`build-release-apk` skills.

## Related skills
| Skill | Purpose |
|---|---|
| `build-release-apk` | Build a signed release AAB/APK |
| `deploy-api` | Publish + scp + restart the backend on the Oracle VM |
| `env-setup-local` | Install/repair local nginx-in-front-of-Kestrel |
| `run-adb` | `adb reverse tcp:80 tcp:80` for USB-connected devices |
| `update-version` | Bump version across API + client, then commit |
| `update-docs` | Scan recent changes, propose + apply doc updates |

## Release & deploy history
Not tracked here as a manual log — it drifts stale (this section previously stopped at v2.3.0 while the repo had already moved to v2.4.0) and duplicates what git already records reliably. For version-bump commits: `git log --oneline -- Client/trackmate/pubspec.yaml Api/TrackMate.Api/TrackMate.Api.csproj`. For actual deploy timestamps: `ssh oracle "sudo journalctl -u trackmate-api.service --no-pager"`.
