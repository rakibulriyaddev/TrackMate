---
title: push_notification_provider.dart
type: file
dart_path: lib/core/providers/push_notification_provider.dart
---

# push_notification_provider.dart

## Purpose

Riverpod wiring for [[push_notification_service|push_notification_service.dart]]: a singleton service provider plus the `notificationBarProvider` state that backs the in-app notification bell/center (see [[notification_bar|notification_bar.dart]]).

## Key Providers

| Provider | Type | Purpose |
|----------|------|---------|
| `notificationBarProvider` | `NotifierProvider<NotificationBarNotifier, List<PendingNotification>>` | The in-memory list of pending/undismissed pushes, newest first. Source of truth for the notification bar UI. |
| `pushNotificationServiceProvider` | `Provider<PushNotificationService>` | Constructs the singleton `PushNotificationService`, reusing the same authenticated `Dio` instance as every other API client (`authApiClientProvider.dio`). Wires its three callbacks to `NotificationBarNotifier`'s `add`/`clearAll`/`dismiss`. Disposed via `ref.onDispose(service.dispose)`. |
| `pushRegistrationProvider` | `FutureProvider<void>` | Watches `authStateProvider`; whenever there's a signed-in user, calls `service.registerForUser()`. Mirrors `signalRConnectionProvider`'s auth-driven lifecycle. Must be read (not just defined) from somewhere — `HomeScreen` does so in `initState` to activate it. |

## Key Class

**`NotificationBarNotifier extends Notifier<List<PendingNotification>>`**
- `build()` — starts empty (`const []`).
- `add(item)` — prepends `item`, removing any prior entry for the same `conversationId` first (so a second push from the same conversation replaces rather than duplicates the tray entry).
- `dismiss(conversationId)` — removes the entry for that conversation.
- `clearAll()` — resets to `const []`.

## Dependencies

- [[push_notification_service|push_notification_service.dart]] — `PushNotificationService`, `PendingNotification`
- [[../../03_Entry/frontend/auth_api_client|auth_api_client]] (via `authApiClientProvider`) — shared Dio instance
- [[../../features/auth/presentation/providers/auth_provider|auth_provider]] — `authStateProvider`, drives `pushRegistrationProvider`

## Notes

`pushNotificationServiceProvider` and `pushRegistrationProvider` are both read from [[../../04_Home/frontend/home_screen|home_screen.dart]]'s `initState` (04_Home is the correct feature folder for `home_screen.dart` itself — it just consumes these providers) — `initialize()` (permission + listeners) plus `pushRegistrationProvider` (token sync tied to auth state) together cover the full lifecycle, paralleling how `signalRConnectionProvider` is started alongside them.
