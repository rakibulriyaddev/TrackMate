# Workflows

How TrackMate ships and how to run it day-to-day. Command-level detail lives in the Claude Code skills listed inline; this doc is the narrative + the "why" behind the process.

## App identity & signing
- `applicationId`/`namespace`: `com.trackmate.app` (`Client/android-native/app/build.gradle.kts`) — permanent once published, cannot change later. Unchanged from the old Flutter project — same Play Store listing continues under the native rewrite.
- Upload keystore (`upload-keystore.jks`, `key.properties`, both gitignored) was carried over from the Flutter project into `Client/android-native/{,app/}` when it was removed (2026-08-25). `build.gradle.kts`'s `signingConfigs.release` reads `key.properties` (rootProject-relative) and falls back to debug signing if the file is absent — same convention the old Flutter project used. Verified 2026-08-26: `assembleRelease` produces a real `app-release.apk` signed with APK Signature Scheme v2 (v1/JAR signing off by default at `minSdk 26`, which is fine — v2 is all Android 7.0+ requires).
- **Back the keystore up in at least two private places** (both `upload-keystore.jks` and `key.properties`, which holds its passwords). They are gitignored, so a lost machine loses them, and without them no installed app can be updated.
- **Google Sign-In is coupled to package name + signing certificate SHA-1**, registered as an Android OAuth client in Google Cloud Console (reflected in `app/google-services.json` — tracked in git for this project, unlike the old Flutter copy which was gitignored). Any `applicationId` change or new signing key (debug → upload keystore) requires adding a matching Android OAuth client entry in Google Cloud Console, then re-downloading `google-services.json` — otherwise Google Sign-In fails with a developer-error on that build. Upload keystore's cert SHA-1, from 2.18.0 on: `6A:5F:48:FC:76:6E:3A:1D:64:D3:22:C3:03:4A:0D:3E:BE:27:C6:4C`. It replaced the key used up to 2.17.0 (`1C:EE:2C:DA:…:26:49`), which was lost — see the 2027-01-01 entry in [DECISIONS.md](DECISIONS.md). The new SHA-1 must be registered in the Firebase/Google Cloud project, or Google Sign-In fails in release builds.

## Versioning
- `Client/android-native/app/build.gradle.kts` `defaultConfig { versionName = "X.Y.Z"; versionCode = N }` — `X.Y.Z` is semantic (`MAJOR.MINOR.PATCH`), `N` is the integer Android `versionCode` and must strictly increase on every Play Console upload. No separate manifest file like the old `pubspec.yaml` — both live directly in the Gradle build script.
- Bump PATCH for fixes, MINOR for features, MAJOR for breaking changes; always bump `versionCode`.
- Backend has its own independent `<Version>X.Y.Z</Version>` in `TrackMate.Api.csproj`, read at runtime by `AppController` via `AssemblyInformationalVersionAttribute` reflection. `<IncludeSourceRevisionInInformationalVersion>false</IncludeSourceRevisionInInformationalVersion>` sits next to it — without that flag the .NET SDK appends the git commit hash to the informational version whenever `.git` is present, which would otherwise leak into the public `/api/app/version` response.
- **Convention**: only bump the backend's MAJOR/MINOR component when the *app* needs updating; routine backend-only deploys should only move the build/patch component so they don't spuriously prompt every client to update.
- Use the `update-version` skill to bump both together — never bump `build.gradle.kts`'s version fields manually mid-build/release (the release skill expects the version to already be set beforehand).

## Version display & update-check mechanism
The splash screen shows the app's own version (`SplashViewModel.versionLabel`, reading `BuildConfig.VERSION_NAME`) — not the backend's, since the two release independently.

On launch, `SplashViewModel.resolve()` (`ui/splash/SplashViewModel.kt`) always calls `AppRepository.authenticateOnStartup()` — even with no stored refresh token, so the version-check-and-gate runs on every cold start, logged in or not — sending the stored token if present. The backend (`AppController`) returns both the version and a server-confirmed `isAuthenticated`. The two results feed two independent things:
- **Version** → `AppUpdateRepository.checkForUpdate()` compares at **major.minor granularity only**, and reports severity through `AppUpdateStateHolder`:
  - Backend MAJOR ahead → forced prompt, no dismiss button, stays up until the user updates.
  - Backend MINOR ahead (same MAJOR) → dismissible nudge.
  - Otherwise → no prompt.
- **`isAuthenticated`** → routes `SplashViewModel` to `SplashRoute.Home` or `SplashRoute.Login`.

Gate order matters, mirrored exactly from the Flutter implementation: update severity must resolve to `NONE` *before* the location gate runs, which must resolve *before* `SplashViewModel` emits its final route — see the comments in `SplashViewModel.resolve()`.

Since the app isn't currently published on Play Store, the in-app prompt (`UpdateOverlay`, `ui/update/UpdateOverlay.kt`) downloads and installs the APK directly rather than a Play Store deep link — `AppUpdateDownloadRepository` handles the download, retrying up to `MAX_DOWNLOAD_RETRIES` times before showing an unrecoverable error.

**Implementation note.** `UpdateOverlay` is rendered as a `Box` sibling of the `NavHost` in `MainActivity.onCreate()`'s `setContent {}`, not as a navigated destination — for the same reason as the old Flutter app: a screen-level dialog would get dismissed by navigation before the user could act on it. This lets the overlay stay on top and survive the Splash → Login/Home transition, mirroring the old `MaterialApp.router`-level `UpdateOverlay` almost exactly (persistent `Stack`/`Box` sibling above the router, driven by observable state rather than a pushed route).

## Android release process (Play Store internal testing)
**Not yet the live path** — set up but the app isn't published on Play Store yet; see "Raw APK sideload process" below for what's actually active today.
1. Bump `versionName`/`versionCode` in `Client/android-native/app/build.gradle.kts` (via `update-version` skill).
2. `./gradlew bundleRelease` → produces `app/build/outputs/bundle/release/app-release.aab`.
3. Play Console → app → Testing → Internal testing → create/select release → upload the `.aab`.
4. Add testers by email (or a Google Group) on the Internal testing page; share the opt-in link once.
5. Testers already opted in get the update automatically through the Play Store — no manual APK distribution needed.

Play Console account creation, app registration, and the OAuth client / `google-services.json` steps above are manual console actions — not automatable from this repo.

## Raw APK sideload process (current primary distribution)
Since the app isn't currently published on Play Store, sideload APK is the actual live distribution path — handled by the **`build-release-apk`** skill.
1. `./gradlew assembleRelease` → `app/build/outputs/apk/release/app-release.apk`. The release `API_BASE_URL` (`https://trackmate.ttzs.live`) is already baked into `build.gradle.kts`'s release buildType, unlike the old Flutter build's `--dart-define` flag.
2. `scp` the **original** `app-release.apk` (not a renamed copy) to `oracle:/var/www/trackmate-downloads/trackmate-X.Y.Z.apk`, then prune versioned archives beyond the last 3 by mtime (`ls -t trackmate-*.apk | tail -n +4 | xargs -r rm --`).
3. `trackmate-X.Y.Z.apk` is what clients fetch. The legacy fixed `app-release.apk` mirror was removed 2026-07-26 (no client hardcodes that name anymore) — do not recreate it. nginx needs no config change either way — `location /downloads/` is a generic `alias`, not a per-file rewrite.
4. In-app update flow (`AppUpdateDownloadRepository`) picks up the new file next time a client's version check trips.

## One-click production deploy (GitHub Actions)
`.github/workflows/deploy.yml` releases the version on `main`, app and API together, from a machine with no local setup. It is manual only: Actions → **Deploy to production** → **Run workflow**, on `main`.
1. Bump both versions (`update-version` skill) and merge to `main`.
2. Build the signed APK and attach it, as `trackmate-X.Y.Z.apk`, to a GitHub release tagged `vX.Y.Z`. The signing key stays out of GitHub; the workflow only checks that the APK carries the release certificate and the right version.
3. Run the workflow. It builds the API, then `.github/scripts/deploy-remote.sh` runs on the VM: checks first, sets nginx's upload limit if missing, publishes the APK, backs up the API to `/home/ubuntu/trackmate-api-backup-<time>`, installs the new one, and puts the old one back if it doesn't start. APK before API, because a new API version tells older apps to download it.

- **Secret**: `DEPLOY_SSH_KEY` (repository secret) is the private SSH key for `ubuntu@` the VM. The VM's public host keys are pinned in `.github/scripts/known_hosts`; update that file if the VM is ever rebuilt.
- **Public logs**: the repo is public, so its Actions logs are too. The script never prints service logs or the env file.
- Old backups and APKs aren't deleted; clear them out by hand now and then.

## Backend release process (Oracle Cloud VM)
Usually through the workflow above; the **`deploy-api`** skill does it by hand from a machine with SSH access.
- Infra: single Oracle Cloud VM (`130.210.41.6`), Ubuntu, nginx as reverse proxy + TLS terminator (Let's Encrypt via certbot) in front of Kestrel. Same VM also hosts an unrelated app (`knowledgehub-api`, port 5000, its own systemd unit + nginx site) — TrackMate is a sibling service, not a dedicated box.
- Domain: `trackmate.ttzs.live` → nginx `server` block at `/etc/nginx/sites-available/trackmate-api` (symlinked into `sites-enabled/`), `proxy_pass`ing to `127.0.0.1:5001`. Port 5001 chosen to avoid colliding with knowledgehub's 5000.
- **Upload size**: that `server` block needs `client_max_body_size 2m;`. nginx's default is 1 MB, which rejects voice messages longer than about 4 minutes with a 413 before they reach the API. Apply with `sudo nginx -t && sudo systemctl reload nginx`. Local nginx needs the same line (the `env-setup-local` skill includes it).
- Process management: systemd unit `/etc/systemd/system/trackmate-api.service` — `Type=simple`, runs `/usr/bin/dotnet /home/ubuntu/trackmate-api/TrackMate.Api.dll`, `WorkingDirectory=/home/ubuntu/trackmate-api`, `Restart=on-failure`. Framework-dependent publish (not self-contained) — VM needs the matching ASP.NET Core runtime installed (`dotnet --list-runtimes` to check before deploying a new target framework).
- Secrets: `EnvironmentFile=/etc/trackmate-api.env` (mode 600, owned by the service user) supplies `ASPNETCORE_ENVIRONMENT`, `ASPNETCORE_URLS=http://127.0.0.1:5001`, `MongoDB__ConnectionString`/`MongoDB__DatabaseName` (Atlas, not local Mongo), `Jwt__Secret` (generated per-environment — **not** the hardcoded value in `appsettings.json`, which is dev-only and should be treated as compromised since it's committed to git), `Google__WebClientId`, and `LocationEncryption__Key` (base64 of 32 random bytes, e.g. `openssl rand -base64 32`; encrypts stored user locations). **The API refuses to start without a valid `LocationEncryption__Key`**, so add it to the env file before deploying a build that includes location encryption, and keep a copy in a password manager — if it's lost, stored locations can't be decrypted (active users re-upload within 30 s, but everyone else's last known location is gone). Never reuse the dev key from `appsettings.Development.json`. Double-underscore keys map to nested `appsettings.json` sections via .NET's built-in environment-variable config provider — no code changes needed to support this.
- Deploy steps: `dotnet publish -c Release -o <dir>` locally → `scp -r <dir> oracle:/home/ubuntu/trackmate-api` → `sudo systemctl restart trackmate-api.service` on the VM. By hand this way, or through the deploy workflow.
- Distribution still goes through Play Store where applicable — Play's own update mechanism is the actual delivery path; the backend only needs to stay compatible with whatever client versions are still in the field. The `/api/app/version` endpoint and update prompt are a *supplementary* nudge for users who haven't picked up an update yet, not a replacement for it.
- If a backend deploy also requires clients to update (breaking API change, new required client feature), bump the backend csproj's MAJOR or MINOR `<Version>` component as part of that deploy so the update prompt fires; otherwise leave it unchanged.

## Local dev environment
- Local nginx mirrors the Oracle VM shape: nginx `:80` → Kestrel `:5001`, same as prod's `trackmate.ttzs.live` → Kestrel `:5001`. Set up/repair via the **`env-setup-local`** skill.
- Android device over USB: debug build's `API_BASE_URL` is `http://localhost:8080` (`app/build.gradle.kts`) — port 80 is privileged on-device, so `adb reverse` forwards device `:8080` to host `:80` instead of a direct `:80`→`:80` mapping. Run `adb reverse tcp:8080 tcp:80` after every USB reconnect/reboot (the **`run-adb`** skill does this). Emulator: use `10.0.2.2` instead (requires a source edit to the debug `buildConfigField`, no runtime override flag).
- Debug builds permit cleartext HTTP to `localhost`/`10.0.2.2` via `app/src/debug/res/xml/network_security_config.xml`; release builds block cleartext (real HTTPS via nginx in prod, see the HTTPS-only decision in [DECISIONS.md](DECISIONS.md)).

## Continuous Integration
`.github/workflows/ci.yml` runs on every push/PR to `main`: backend job (`dotnet restore`/`build` on `Api/TrackMate.slnx`), frontend job (`./gradlew assembleDebug` in `Client/android-native`). Compile-gate only — CI runs no lint or test task for the native client (no ktlint/detekt; the JVM unit tests under `src/test/` only run by hand via `./gradlew :app:testDebugUnitTest`), and nothing deploys automatically: releases are started by hand, through the deploy workflow above or the `deploy-api`/`build-release-apk` skills.

## Related skills
| Skill | Purpose |
|---|---|
| `build-release-apk` | Build a signed release AAB/APK |
| `deploy-api` | Publish + scp + restart the backend on the Oracle VM |
| `deploy-api-local` | Build + run the API locally on `:5001` behind nginx `:80` and verify it serves |
| `env-setup-local` | Install/repair local nginx-in-front-of-Kestrel (+ local MongoDB `:27017`) |
| `run-adb` | `adb reverse tcp:8080 tcp:80` for USB-connected devices |
| `update-version` | Bump version across API + client, then commit |
| `update-docs` | Scan recent changes, propose + apply doc updates |
| `update-docs-since` | Sync docs with every commit since its saved `last_analyzed` watermark, then advance it |

## Release & deploy history
Not tracked here as a manual log — it drifts stale (this section previously stopped at v2.3.0 while the repo had already moved to v2.4.0) and duplicates what git already records reliably. For version-bump commits: `git log --oneline -- Client/android-native/app/build.gradle.kts Api/TrackMate.Api/TrackMate.Api.csproj`. For actual deploy timestamps: `ssh oracle "sudo journalctl -u trackmate-api.service --no-pager"`.
