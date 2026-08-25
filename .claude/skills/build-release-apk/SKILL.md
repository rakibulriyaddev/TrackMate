---
name: build-release-apk
description: Build a release build (AAB for Play Store, or raw APK) of the TrackMate native Android client. Use when the user asks to build a release apk/aab, cut a new release, or prepare an upload for Play Console.
---

Follow these steps in order.

## 0. Signing is not wired up yet — stop and flag this first

`Client/android-native/app/build.gradle.kts` has no `signingConfigs` block. Its `release` buildType currently has no signing config assigned, so `./gradlew assembleRelease`/`bundleRelease` produces an **unsigned** APK/AAB — it cannot be installed or uploaded to Play Console as-is.

The upload keystore exists (`Client/android-native/key.properties`, `Client/android-native/app/upload-keystore.jks`, both gitignored) but nothing reads it yet. Before this skill can actually produce an installable release build, a `signingConfigs.release` block needs to be added to `build.gradle.kts` reading `key.properties` (the standard Android/Gradle pattern the old Flutter project used) — that's a real code change, not something to improvise silently mid-release. **Flag this to the user and confirm how to proceed before continuing** — don't silently add signing config as a side effect of "building a release."

## 1. Confirm scope
Default: raw APK (sideload/manual testing). Only build AAB if user explicitly asks for Play Store upload — no need to ask each time.

Never touch `versionName`/`versionCode` in `build.gradle.kts` — user bumps that manually via the `update-version` skill. Don't edit it, don't ask about bump level.

## 2. Production API URL
Unlike the old Flutter build, no `--dart-define` flag is needed — the release buildType's `API_BASE_URL` is already hardcoded in `app/build.gradle.kts`'s `release { buildConfigField(...) }` block. Just verify it still reads `https://trackmate.ttzs.live` and matches [docs/WORKFLOWS.md](../../../docs/WORKFLOWS.md) before building.

## 3. Build
```bash
cd Client/android-native
./gradlew assembleDebug
```
Sanity compile check first — don't proceed if it fails. There's no lint/test task configured yet (no ktlint/detekt, no tests written), so this compile check is the whole bar, unlike the old `flutter analyze && flutter test`.

Default, raw APK:
```bash
./gradlew assembleRelease
```
Output: `app/build/outputs/apk/release/app-release-unsigned.apk` (unsigned until step 0's gap is resolved)

Or, if AAB explicitly requested (Play Console):
```bash
./gradlew bundleRelease
```
Output: `app/build/outputs/bundle/release/app-release.aab`

Rename the raw APK locally to a human-readable, versioned name — read `versionName` from `app/build.gradle.kts`'s `defaultConfig`, e.g. `2.9.0`:
```bash
cp "Client/android-native/app/build/outputs/apk/release/app-release.apk" "Client/android-native/app/build/outputs/apk/release/TrackMate V2.9.0.apk"
```
This local rename is cosmetic only (readable filename for manual sideloading/sharing) — it must NOT change what gets uploaded to nginx in step 4.

Confirm with `git diff` that no source files changed (`build.gradle.kts` included — version is manual, not this skill's job).

## 4. Upload (APK only)
If this was a raw APK build, this step **overwrites the live, publicly-downloadable file the in-app updater points at**. Stop and ask the user to explicitly confirm before running the `scp` — state the exact version and filename that will be written. Do not proceed on an implicit "build a release" request alone.

The client builds its download URL at runtime from the version the backend just reported, so the server must hold a **versioned** copy per release. No client hardcodes a fixed `app-release.apk` name.

Once confirmed, upload the **original** `app-release.apk` (not the renamed copy from step 3) under the versioned server-side name (`trackmate-X.Y.Z.apk`), then prune old versioned archives beyond the last 3:
```bash
scp "C:/WorkStation/TrackMate/Client/android-native/app/build/outputs/apk/release/app-release.apk" oracle:/var/www/trackmate-downloads/trackmate-2.9.0.apk
ssh oracle "cd /var/www/trackmate-downloads && ls -t trackmate-*.apk | tail -n +4 | xargs -r rm --"
```
(Replace `2.9.0` with the actual `versionName`.) The prune keeps the 3 most-recently-uploaded versioned files by mtime and deletes the rest. `nginx`'s `location /downloads/` is a generic `alias` (no per-file rewrite), so no nginx config change is ever needed for new filenames. Skip this step for AAB builds — those go to Play Console manually, not this path.

## 5. Update README download link (APK only, after upload confirmed)
`README.md`'s "Download the latest release APK" link hardcodes a versioned filename (`trackmate-X.Y.Z.apk`) — goes stale every release. After a confirmed upload, `Edit` that link to the new version.

## 6. Report
Tell the user: output file path(s) + size (both the original and the versioned local copy, if APK), current version (unchanged), whether it was AAB or APK, whether it's actually signed (flag clearly if still blocked on step 0), whether the APK was uploaded to the download path, whether the README link was updated, and the manual next step (Play Console → Testing → Internal testing → upload) if AAB — see [docs/WORKFLOWS.md](../../../docs/WORKFLOWS.md) for the full checklist.
