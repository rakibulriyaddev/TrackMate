---
name: build-release-apk
description: Build a signed release build (AAB for Play Store, or raw APK) of the TrackMate Flutter client. Use when the user asks to build a release apk/aab, cut a new release, or prepare an upload for Play Console.
---

Follow these steps in order. Don't skip the baseUrl or signing checks — both cause silent, hard-to-debug failures if missed.

## 1. Confirm scope
Default: raw APK (sideload/manual testing). Only build AAB if user explicitly asks for Play Store upload — no need to ask each time.

Never touch `pubspec.yaml`'s `version:` — user bumps that manually. Don't edit it, don't ask about bump level.

## 2. Point at production API
`Client/trackmate/lib/core/constants/api_constants.dart`'s `baseUrl` reads `String.fromEnvironment('API_BASE_URL', defaultValue: 'http://localhost')` — no source edit needed. Pass the prod URL at build time via `--dart-define` (step 5). Verify the domain against [docs/WORKFLOWS.md](../../../docs/WORKFLOWS.md) in case it changed — currently `https://trackmate.ttzs.live`.

## 3. Check release signing
```bash
ls Client/trackmate/android/key.properties
```
- Present → real upload keystore, good.
- Missing → build falls back to **debug signing**. This works but breaks Play Console's upload-key continuity if this isn't the very first release, and per [docs/WORKFLOWS.md](../../../docs/WORKFLOWS.md) any signing-key change requires a matching Android OAuth client update in Google Cloud Console + re-downloaded `google-services.json`, or Google Sign-In breaks with a developer-error on that build. Flag this to the user before proceeding if the file is missing — don't silently continue.

## 4. Build
```bash
cd Client/trackmate
flutter pub get
flutter analyze --no-fatal-infos
flutter test
```
Don't proceed if `analyze` or `test` fail — this is the same bar `Client/trackmate/CLAUDE.md` sets for "frontend work done," and a release build is exactly the point that bar matters most. `--no-fatal-infos` because the repo currently has ~75 pre-existing info-level lints (mostly `withOpacity` deprecation notices); only warnings/errors should block a release.

Default, raw APK:
```bash
flutter build apk --target-platform android-arm64 --dart-define=API_BASE_URL=https://trackmate.ttzs.live
```
Output: `build/app/outputs/flutter-apk/app-release.apk` (~15-18MB, not ~50MB)

Or, if AAB explicitly requested (Play Console):
```bash
flutter build appbundle --target-platform android-arm64 --dart-define=API_BASE_URL=https://trackmate.ttzs.live
```
Output: `build/app/outputs/bundle/release/app-release.aab`

Rename the raw APK locally to a human-readable, versioned name — read the version from `pubspec.yaml`'s `version:` line (part before the `+build`), e.g. `2.1.0`:
```bash
cp "Client/trackmate/build/app/outputs/flutter-apk/app-release.apk" "Client/trackmate/build/app/outputs/flutter-apk/TrackMate V2.1.0.apk"
```
This local rename is cosmetic only (readable filename for manual sideloading/sharing) — it must NOT change what gets uploaded to nginx in step 5, since the in-app updater links a fixed URL.

**Always pass `--target-platform android-arm64`.** This is the flag that actually restricts output to arm64-v8a — `android/app/build.gradle.kts`'s `ndk.abiFilters` alone does NOT shrink the build: it only filters native `.so` files from NDK/JNI plugins, not Flutter's own bundled engine/AOT libs (`libflutter.so`, `libapp.so`), which the Flutter tool controls via this flag, not gradle. Confirmed by testing — `abiFilters` alone left the APK at 51.6MB unchanged; only `--target-platform` actually reduced it.

Confirm with `git diff` that no source files changed (pubspec.yaml included — version is manual, not this skill's job).

## 5. Upload (APK only)
If this was a raw APK build, this step **overwrites the live, publicly-downloadable file real users' in-app updater points at** (`https://trackmate.ttzs.live/downloads/app-release.apk`). Stop and ask the user to explicitly confirm before running the `scp` — state the exact file and URL that will be overwritten. Do not proceed on an implicit "build a release" request alone.

Once confirmed, upload the **original** `app-release.apk` (not the renamed copy from step 4) to the nginx-served download path on the Oracle VM — this is what the in-app update dialog links to (`update_dialog` → `ApiConstants.apkDownloadUrl`, not Play Store):
```bash
scp "C:/WorkStation/TrackMate/Client/trackmate/build/app/outputs/flutter-apk/app-release.apk" oracle:/var/www/trackmate-downloads/app-release.apk
```
Server-side path and filename stay generic (`app-release.apk`) every release, regardless of version — nginx just serves whatever's at that fixed path. So the public URL (`https://trackmate.ttzs.live/downloads/app-release.apk`) never changes and `ApiConstants.apkDownloadUrl` never needs a code update. The versioned `TrackMate Vx.x.x.apk` name from step 4 is local-only, for the person handling the build to tell releases apart — never upload it under that name. Skip this step for AAB builds — those go to Play Console manually, not this path.

## 6. Report
Tell the user: output file path(s) + size (both the original and the versioned local copy, if APK), current version (unchanged), whether it was AAB or APK, whether the APK was uploaded to the download path, and the manual next step (Play Console → Testing → Internal testing → upload) if AAB — see [docs/WORKFLOWS.md](../../../docs/WORKFLOWS.md) for the full checklist.
