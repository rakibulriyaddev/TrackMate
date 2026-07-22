---
name: build-release-apk
description: Build a signed release build (AAB for Play Store, or raw APK) of the TrackMate Flutter client. Use when the user asks to build a release apk/aab, cut a new release, or prepare an upload for Play Console.
---

Follow these steps in order. Don't skip the baseUrl or signing checks — both cause silent, hard-to-debug failures if missed.

## 1. Confirm scope
Ask the user (if not already clear from their message):
- AAB (Play Store upload, default) or raw APK (sideload/manual testing)?

Never touch `pubspec.yaml`'s `version:` — user bumps that manually. Don't edit it, don't ask about bump level.

## 2. Point at production API
`Client/trackmate/lib/core/constants/api_constants.dart`'s `baseUrl` reads `String.fromEnvironment('API_BASE_URL', defaultValue: 'http://localhost:7000')` — no source edit needed. Pass the prod URL at build time via `--dart-define` (step 5). Verify the domain against [KnowledgeGraph/_Shared/Release.md](../../../KnowledgeGraph/_Shared/Release.md) in case it changed — currently `https://trackmate.ttzs.live`.

## 3. Check release signing
```bash
ls Client/trackmate/android/key.properties
```
- Present → real upload keystore, good.
- Missing → build falls back to **debug signing**. This works but breaks Play Console's upload-key continuity if this isn't the very first release, and per [KnowledgeGraph/_Shared/Release.md](../../../KnowledgeGraph/_Shared/Release.md) any signing-key change requires a matching Android OAuth client update in Google Cloud Console + re-downloaded `google-services.json`, or Google Sign-In breaks with a developer-error on that build. Flag this to the user before proceeding if the file is missing — don't silently continue.

## 4. Build
```bash
cd Client/trackmate
flutter pub get
```
Then, AAB (default, for Play Console):
```bash
flutter build appbundle --target-platform android-arm64 --dart-define=API_BASE_URL=https://trackmate.ttzs.live
```
Output: `build/app/outputs/bundle/release/app-release.aab`

Or raw APK:
```bash
flutter build apk --target-platform android-arm64 --dart-define=API_BASE_URL=https://trackmate.ttzs.live
```
Output: `build/app/outputs/flutter-apk/app-release.apk` (~15-18MB, not ~50MB)

**Always pass `--target-platform android-arm64`.** This is the flag that actually restricts output to arm64-v8a — `android/app/build.gradle.kts`'s `ndk.abiFilters` alone does NOT shrink the build: it only filters native `.so` files from NDK/JNI plugins, not Flutter's own bundled engine/AOT libs (`libflutter.so`, `libapp.so`), which the Flutter tool controls via this flag, not gradle. Confirmed by testing — `abiFilters` alone left the APK at 51.6MB unchanged; only `--target-platform` actually reduced it.

Confirm with `git diff` that no source files changed (pubspec.yaml included — version is manual, not this skill's job).

## 5. Upload (APK only)
If this was a raw APK build, upload it to the nginx-served download path on the Oracle VM — this is what the in-app update dialog links to ([[update_dialog]] → `ApiConstants.apkDownloadUrl`, not Play Store):
```bash
scp "C:/WorkStation/TrackMate/Client/trackmate/build/app/outputs/flutter-apk/app-release.apk" oracle:/var/www/trackmate-downloads/app-release.apk
```
Same filename every time, so the public URL (`https://trackmate.ttzs.live/downloads/app-release.apk`) never changes. Skip this step for AAB builds — those go to Play Console manually, not this path.

## 6. Report
Tell the user: output file path + size, current version (unchanged), whether it was AAB or APK, whether the APK was uploaded to the download path, and the manual next step (Play Console → Testing → Internal testing → upload) if AAB — see [KnowledgeGraph/_Shared/Release.md](../../../KnowledgeGraph/_Shared/Release.md) for the full checklist.
