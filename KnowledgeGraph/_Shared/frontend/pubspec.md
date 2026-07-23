---
title: pubspec.yaml
type: file
dart_path: pubspec.yaml
---

# pubspec.yaml

## Purpose

Flutter project manifest: package metadata, version, and all dependencies.

## Key Sections

- **`version`** — `major.minor.patch+buildNumber`, e.g. `2.0.0+4`. See [[../Release|Release]] for the full versioning scheme; never bumped automatically by any skill.
- **Dependencies** — notable ones: `dio` (HTTP), `flutter_riverpod` (state), `go_router` (routing), `flutter_map`/`latlong2` (map), `geolocator` (GPS), `signalr_netcore` (real-time chat), `google_sign_in` (OAuth), `flutter_secure_storage` (token storage), `open_filex` (update APK install).
- **Push notification dependencies (new)**:
  - `firebase_core` — required bootstrap package for any Firebase plugin; `Firebase.initializeApp()` in [[main|main.dart]].
  - `firebase_messaging` — FCM: token fetch/refresh, foreground/background message streams, `onBackgroundMessage` isolate entry point. See [[../../05_Conversation/frontend/push_notification_service|push_notification_service]].
  - `flutter_local_notifications` — shows the actual system notification when a message arrives in the foreground (FCM alone doesn't auto-display a tray notification while the app is in front).
- **`flutter_native_splash`** / **`flutter_launcher_icons`** — root-level (not nested under `flutter:`) config blocks for the splash screen and app icon generation tools.

## Dependencies

- [[../Release|Release]] — versioning scheme, build commands that read this file
- [[../../05_Conversation/frontend/push_notification_service|push_notification_service]], [[../../01_Startup/frontend/main|main]] — consumers of the three new Firebase/notification packages
- [[android_manifest]] — the Android-side plugin registration these packages' merged manifests contribute to

## Notes

`update-version` skill and `build-release-apk` skill are the only things expected to touch `version:` — per user preference, no automated code change should bump it.
