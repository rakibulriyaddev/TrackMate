---
title: push_notification_provider.dart
type: file
dart_path: lib/core/providers/push_notification_provider.dart
---

# push_notification_provider.dart

## Purpose

Riverpod wiring for [[push_notification_service|push_notification_service.dart]]: the singleton service provider plus the auth-driven registration provider.

## Key Providers

| Provider | Type | Purpose |
|----------|------|---------|
| `pushNotificationServiceProvider` | `Provider<PushNotificationService>` | Constructs the singleton `PushNotificationService`, reusing the same authenticated `Dio` instance as every other API client (`authApiClientProvider.dio`). Disposed via `ref.onDispose(service.dispose)`. |
| `pushRegistrationProvider` | `FutureProvider<void>` | Watches `authStateProvider`; whenever there's a signed-in user, calls `service.registerForUser()`. Mirrors `signalRConnectionProvider`'s auth-driven lifecycle. Must be read (not just defined) from somewhere — `HomeScreen` does so in `initState` to activate it. |

## Dependencies

- [[push_notification_service|push_notification_service.dart]] — `PushNotificationService`
- [[../../03_Entry/frontend/auth_api_client|auth_api_client]] (via `authApiClientProvider`) — shared Dio instance
- [[../../features/auth/presentation/providers/auth_provider|auth_provider]] — `authStateProvider`, drives `pushRegistrationProvider`

## Notes

`pushNotificationServiceProvider` and `pushRegistrationProvider` are both read from [[../../04_Home/frontend/home_screen|home_screen.dart]]'s `initState` (04_Home is the correct feature folder for `home_screen.dart` itself — it just consumes these providers) — `initialize()` (permission + listeners) plus `pushRegistrationProvider` (token sync tied to auth state) together cover the full lifecycle, paralleling how `signalRConnectionProvider` is started alongside them.

**`NotificationBarNotifier`/`notificationBarProvider` removed** (user request — dropped the in-app notification bell/tray in the home AppBar). The service no longer reports pending-push state anywhere; it only drives real OS push (FCM + local notifications). See [[push_notification_service|push_notification_service.dart]] and [[notification_bar|notification_bar.dart]] (file deleted).
