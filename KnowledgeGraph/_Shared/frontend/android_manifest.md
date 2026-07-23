---
title: AndroidManifest.xml (app-level)
type: file
dart_path: android/app/src/main/AndroidManifest.xml
---

# AndroidManifest.xml (app-level)

## Purpose

Android app manifest for the Flutter client: permissions, the main activity, and plugin-required `<meta-data>`/`<queries>` entries.

## Key Sections

- **Permissions** — `INTERNET`, `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `REQUEST_INSTALL_PACKAGES`.
- **`.MainActivity`** — `singleTop` launch mode, `taskAffinity=""`, `NormalTheme` meta-data (background shown while Flutter initializes), `MAIN`/`LAUNCHER` intent filter.
- **`flutterEmbedding` meta-data** — required by the Flutter tool for `GeneratedPluginRegistrant`.
- **FCM default-notification meta-data** (new):
  - `com.google.firebase.messaging.default_notification_channel_id` = `chat_messages`
  - `com.google.firebase.messaging.default_notification_icon` = `@mipmap/ic_launcher`

  These are fallbacks FCM's own tray display uses when the app is backgrounded/terminated (no Dart code running to build the notification itself). They match the `chat_messages` channel and `@mipmap/ic_launcher` icon that [[../../05_Conversation/frontend/push_notification_service|push_notification_service.dart]] sets up for foreground-shown local notifications via `flutter_local_notifications` — so both delivery paths (foreground local-notification vs. background FCM-tray) land in the same channel with the same icon.
- **`<queries>`** — `PROCESS_TEXT` (Flutter's text-selection plugin), plus `market://` and `https://` schemes for `url_launcher` to resolve Play Store links.

## Notes

`POST_NOTIFICATIONS` (the Android 13+ runtime notification permission) is **not** declared explicitly in this manifest — it's contributed automatically by the `firebase_messaging` plugin's own merged manifest. [[../../05_Conversation/frontend/push_notification_service|push_notification_service.dart]]`.initialize()` still calls `FirebaseMessaging.instance.requestPermission(...)` at runtime to actually prompt the user for it.

## Dependencies

- [[../../05_Conversation/frontend/push_notification_service|push_notification_service]] — the channel id/icon these meta-data entries must match
- `firebase_messaging`, `flutter_local_notifications` plugins (see [[pubspec]])
