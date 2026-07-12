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

## Android release process (Play Store internal testing)
1. Bump `version` in `pubspec.yaml`.
2. `flutter build appbundle` → produces `build/app/outputs/bundle/release/app-release.aab`.
3. Play Console → app → Testing → Internal testing → create/select release → upload the `.aab`.
4. Add testers by email (or a Google Group) on the Internal testing page; share the opt-in link once.
5. Testers already opted in get the update automatically through the Play Store — no manual APK distribution needed.

Play Console account creation, app registration, and the OAuth client / google-services.json steps above are manual console actions — not automatable from this repo.

## Backend release process (EC2)
- Deploy = pull latest, `dotnet build`/`publish`, restart the running process (systemd service or equivalent) behind Nginx.
- Backend has no separate version-check endpoint for clients — since distribution goes through Play Store, Play's own update mechanism handles notifying users; the backend only needs to stay compatible with whatever client versions are still in the field.
