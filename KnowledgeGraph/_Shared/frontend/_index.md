---
title: _Shared/frontend/
type: index
---

# _Shared / frontend

Flutter infrastructure: the root `App` widget, GoRouter, shared Dio instance chain, theme, form utilities, and reusable widgets. Every feature depends on some subset of these files.

## Files

| Name | Purpose |
|------|---------|
| [[app]] | Root `MaterialApp.router` widget — wires `GoRouter` and `AppTheme` |
| [[app_router]] | GoRouter configuration; auth-redirect guard watching `authStateProvider` |
| [[api_constants]] | Base URL and all endpoint path constants |
| [[app_theme]] | Material 3 `ThemeData` — light theme only |
| [[error_utils]] | Extracts user-friendly error messages from `DioException` and server responses |
| [[geo_utils]] | Straight-line (haversine) distance + formatting — shared by the map tab and DM distance subtitle |
| [[validators]] | Form field validators: required, email, min-length, password match |
| [[app_scaffold]] | Shared `Scaffold` wrapper with consistent `AppBar` styling |
| [[loading_button]] | `ElevatedButton` that shows a `CircularProgressIndicator` while `isLoading` |
| [[app_providers]] | Root-level Riverpod `ProviderScope` overrides (used in tests and `main()`) |
| [[signal_r_service]] | Wraps `signalr_netcore` `HubConnection`; exposes `Stream<ChatMessage>` for real-time messages |
| [[signal_r_provider]] | Riverpod providers that manage `SignalRService` lifecycle and auto-connect on auth state |
| [[location_upload_service]] | Periodic 30-s background GPS upload service; started by `HomeScreen` on mount |
| [[location_status_service]] | App-lifetime location awareness (`locationAvailableNotifier`, `attemptEnableLocation()`); started by `main.dart`, read by home's banner and the map's hard gate |
| [[app_version_service]] | Fetches frontend (`pubspec.yaml`) version + calls `/api/app/authenticate` — the app's cold-start auth decision (validate/refresh tokens), combined with the backend version string |
| [[update_checker]] | Compares app vs. backend version (major.minor only); holds `updateSeverityNotifier` |
| [[update_dialog]] | `UpdateOverlay` widget — renders the update prompt, drives the in-app download/install progress UI |
| [[update_downloader]] | Downloads the update APK in-app via `Dio` and hands off to `open_filex` for install |
| [[build_gradle]] | Android/Gradle build config — signing, `applicationId`, arm64-v8a-only native library restriction |
| [[android_manifest]] | App-level `AndroidManifest.xml` — permissions, main activity, FCM default-notification-channel meta-data |
| [[pubspec]] | Project manifest — version, all dependencies (including the new push-notification packages) |

## Shared Dio Instance Chain
```
AuthApiClient.dio   ← one Dio instance with base URL + JWT interceptor
        ↓ shared
SocialApiClient (04_Home)   uses same Dio → inherits headers + 401 auto-refresh
ChatApiClient (05_Conversation)   uses same Dio → inherits headers + 401 auto-refresh
```

## Real-Time & Background Services
```
signal_r_provider
    ↓ signalRServiceProvider    singleton HubConnection
    ↓ signalRConnectionProvider watches authStateProvider → connect/disconnect

location_upload_service
    ↓ locationUploadServiceProvider   Timer.periodic(30s) → PUT /api/social/location
    └─ started by HomeScreen.initState
    └─ skips its tick if locationAvailableNotifier is false
```

## Location Awareness (non-blocking, except on the map)
```
main.dart RootApp.initState → locationStatusMonitor.start()   (app-lifetime, independent of splash/routing)
    ↓ Geolocator.getServiceStatusStream() → recheck()   (real-time GPS-toggle changes)
    ↓ AppLifecycleState.resumed → recheck()             (catches permission changes, no stream for those)
    ↓
locationAvailableNotifier (ValueNotifier<bool>)
    ├─ read by HomeScreen  → non-blocking, non-dismissing reminder banner
    └─ read by MapTab      → hard gate, replaces the map entirely (the one mandatory case)

attemptEnableLocation() — shared fix-it action for both banner and gate:
  checkPermission() → requestPermission() if denied (native chooser) → openAppSettings() if deniedForever
  → if granted but service off → openLocationSettings()
  → recheck()
```

## GoRouter Guard
```
app_router
    ↓ watches authStateProvider
    ├─ unauthenticated → redirect to /login
    └─ authenticated   → allow through to /home, /conversation/:id, etc.
```
