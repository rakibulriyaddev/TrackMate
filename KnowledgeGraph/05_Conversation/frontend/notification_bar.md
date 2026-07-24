---
title: notification_bar.dart
type: file
dart_path: lib/features/home/presentation/widgets/notification_bar.dart
status: removed
---

# notification_bar.dart

> **REMOVED** — file deleted per user request ("no need this bell icon at all"). The bell/badge/tray UI is gone from [[../../04_Home/frontend/home_screen|home_screen.dart]]'s AppBar. The bar-state plumbing it depended on (`PendingNotification`, `NotificationBarNotifier`, `notificationBarProvider`, and `PushNotificationService`'s callback params) was removed too as dead code — see [[push_notification_provider|push_notification_provider.dart]] and [[push_notification_service|push_notification_service.dart]]. Kept below for history.

## Purpose (historical)

The in-app "notification bar" required alongside real OS push notifications: a bell icon with an unread-count badge in the home AppBar, opening a lightweight bottom-sheet notification center listing pending/undismissed pushes with per-item dismiss and a "Clear all" action. Backed entirely by [[push_notification_provider|push_notification_provider.dart]]'s `notificationBarProvider`.

## Key Classes / Functions

- **`NotificationBell`** — `ConsumerWidget`. Watches `notificationBarProvider.length` for the badge count (capped display at `"9+"`). Tap opens `_NotificationBarSheet` via `showModalBottomSheet`. Rendered in [[../../04_Home/frontend/home_screen|home_screen.dart]]'s AppBar `actions`, before the overflow menu.
- **`_NotificationBarSheet`** — `ConsumerWidget`. Rounded bottom sheet, max height 70% of screen. Header row with title + a "Clear all" `TextButton` (only shown when `items.isNotEmpty`) that calls `pushNotificationServiceProvider`'s `clearAll()` and pops. Empty state: "No notifications". Otherwise a `ListView.separated` of `_NotificationTile`.
- **`_NotificationTile`** — `ConsumerWidget`. One `ListTile` per `PendingNotification`: title, single-line preview subtitle, and a per-item close (`X`) button calling `pushNotificationServiceProvider.dismiss(item.conversationId)`. Tapping the tile itself clears the **entire** tray (`clearAll()`, matching tap-from-system-notification behavior — see [[push_notification_service|push_notification_service.dart]]), pops the sheet, and navigates to `HomeRoutes.conversationPath(item.conversationId)`.

## Data Flow

```
notificationBarProvider (List<PendingNotification>)
    ↑ populated by PushNotificationService._handleForegroundMessage
    │  (via NotificationBarNotifier.add — see push_notification_provider.dart)
    │
NotificationBell — watches .length for the badge
    └─ tap → _NotificationBarSheet
              ├─ per-item dismiss → pushNotificationServiceProvider.dismiss(id)
              ├─ item tap         → pushNotificationServiceProvider.clearAll() + navigate
              └─ "Clear all"      → pushNotificationServiceProvider.clearAll()
```

## Dependencies

- [[push_notification_provider|push_notification_provider.dart]] — `notificationBarProvider`, `pushNotificationServiceProvider`
- [[push_notification_service|push_notification_service.dart]] — `PendingNotification`, `dismiss`/`clearAll` methods
- [[../../04_Home/frontend/home_routes|home_routes]] — `HomeRoutes.conversationPath`
- `go_router` — `context.go(...)` on tile tap

## Notes

Design tokens are a local `_C` class mirroring `home_screen.dart`'s palette (not imported from the shared theme) — same pattern used by [[../../05_Conversation/frontend/conversation_screen|conversation_screen.dart]]'s `_AppColors`/`_AppTypography`.
