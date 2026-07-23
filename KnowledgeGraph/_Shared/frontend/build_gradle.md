---
title: build.gradle.kts (app-level)
type: file
dart_path: android/app/build.gradle.kts
---

# build.gradle.kts (app-level)

## Purpose

Android/Gradle build config for the Flutter client: application ID, SDK versions, release signing, and native-library architecture restriction.

## Key Sections

- **`applicationId`/`namespace`** — `com.trackmate.app`, permanent once published (see [[../Release|Release]]).
- **Release signing** — reads `android/key.properties` (gitignored) for the upload keystore; falls back to **debug signing** if the file is absent so `flutter run --release` still works before the keystore exists. See [[../Release|Release]] for the Google Sign-In coupling gotcha (signing-key change requires a matching Android OAuth client + re-downloaded `google-services.json`).
- **`ndk.abiFilters += "arm64-v8a"`** — restricts native `.so` libraries to arm64-v8a, dropping 32-bit ARM (`armeabi-v7a`) and x86/x86_64 device support intentionally (all target devices are 64-bit ARM).
- **`compileOptions.isCoreLibraryDesugaringEnabled = true`** + `dependencies { coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.4") }` — required by `flutter_local_notifications` 18.0.1, which needs desugared Java 8+ APIs on older Android runtimes. Without this, release builds fail at the `:app:checkReleaseAarMetadata` Gradle task with "Dependency ':flutter_local_notifications' requires core library desugaring to be enabled".

## Notes — `abiFilters` alone does NOT shrink the build

`ndk.abiFilters` only filters native libraries compiled via the Android NDK/JNI (plugin native code). It does **not** touch Flutter's own bundled engine and Dart AOT libraries (`libflutter.so`, `libapp.so`), which make up most of a release build's size — those are controlled by the Flutter tool itself via the `--target-platform` build flag, not by gradle.

Confirmed by testing: adding `abiFilters` alone left a release APK at 51.6MB (unchanged from an unrestricted universal build). Only rebuilding with `flutter build apk --target-platform android-arm64` actually reduced it, to 18.1MB. The `build-release-apk` skill (`.claude/skills/build-release-apk/SKILL.md`) always passes `--target-platform android-arm64` for this reason — `abiFilters` is kept as a belt-and-suspenders gradle-level restriction but isn't sufficient by itself.

## Dependencies

- [[../Release|Release]] — signing, versioning, and the arm64-only build decision
- `build-release-apk` skill — the actual build command that makes the arm64 restriction effective
