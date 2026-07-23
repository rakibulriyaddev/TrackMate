---
title: push_notification_service.dart
type: file
dart_path: lib/core/services/push_notification_service.dart
---

# push_notification_service.dart

## Purpose

Owns FCM registration, foreground local-notification display, and tap-to-open navigation for push notifications. Wired up as a Riverpod singleton by [[push_notification_provider|push_notification_provider.dart]], initialized from `HomeScreen.initState` (see [[../../04_Home/frontend/home_screen|home_screen.dart]]).

## Key Classes / Functions

- **`PendingNotification`** — value object `{ conversationId, title, preview, timestamp }` backing the in-app notification bar (see [[notification_bar|notification_bar.dart]]).
- **`firebaseMessagingBackgroundHandler(RemoteMessage)`** — top-level function, `@pragma('vm:entry-point')`, registered via `FirebaseMessaging.onBackgroundMessage(...)` in `main.dart` (see [[../../01_Startup/frontend/main|main.dart]]). Runs in its own isolate with no Flutter engine already spun up, hence the pragma and its own `Firebase.initializeApp()` call. Does nothing beyond that — Android shows the system notification on its own from the FCM `notification` payload while the app is backgrounded/terminated; the handler exists as a hook point in case a data-only payload needs handling later.
- **`PushNotificationService`** — constructed with a `Dio` instance plus three callbacks (`onNewPending`, `onCleared`, `onDismissed`) so it can report pending-notification state changes without depending on Riverpod itself; the actual state (source of truth) lives in [[push_notification_provider|push_notification_provider.dart]]'s `NotificationBarNotifier`.

### Key Methods

| Method | Purpose |
|--------|---------|
| `initialize()` | One-time (idempotent) setup: creates the `chat_messages` Android notification channel, initializes `flutter_local_notifications` with a tap handler, requests OS notification permission (`FirebaseMessaging.instance.requestPermission`), subscribes to `FirebaseMessaging.onMessage` (foreground) and `onMessageOpenedApp` (background tap), and checks `getInitialMessage()` for a cold-start tap. |
| `registerForUser()` | Fetches/syncs the current FCM token to the backend and subscribes to `onTokenRefresh` for the rest of the app's lifetime. Call once authenticated. |
| `_syncToken()` | `GET`s the current token via `FirebaseMessaging.instance.getToken()`, `POST /api/device-token` with it. Silent try/catch — a missed registration just means no push until the next successful sync. |
| `unregisterForUser()` | Best-effort: `DELETE /api/device-token` with the current token, then `FirebaseMessaging.instance.deleteToken()` locally, then cancels the token-refresh subscription. Call on logout. |
| `_handleForegroundMessage(RemoteMessage)` | If the target conversation is [[active_conversation_tracker|ActiveConversationTracker.current]] (i.e. already open on screen), does nothing — the live SignalR append flow already shows the message, so a banner would be a redundant echo. Otherwise reports a `PendingNotification` via `onNewPending` and shows a local notification. |
| `_showLocalNotification(...)` | Shows via `flutter_local_notifications`, using `conversationId.hashCode & 0x7fffffff` as both the notification id and `tag` — a second message from the same conversation updates this same system notification instead of stacking, mirroring the backend's Android `collapseKey` (see [[PushNotificationService]]). |
| `_handleNotificationOpened(RemoteMessage)` / `_openConversationAndClearAll(conversationId)` | On tap (from background or cold start), cancels **all** system notifications and clears the entire in-app list (`onCleared()`) — not just the tapped conversation's — then navigates via `GoRouter.of(rootNavigatorKey.currentContext!).go(HomeRoutes.conversationPath(conversationId))`. Matches common chat-app tray behavior. |
| `clearAll()` / `dismiss(conversationId)` | Manual actions for the notification bar UI — cancel-all / cancel-one, forwarding to `onCleared`/`onDismissed`. |
| `dispose()` | Cancels the token-refresh, `onMessage`, and `onMessageOpenedApp` subscriptions. |

## Data Flow

```
FCM message arrives
  ├─ App foregrounded  → FirebaseMessaging.onMessage → _handleForegroundMessage
  │     ├─ target conversation is ActiveConversationTracker.current → no-op (SignalR already showed it)
  │     └─ otherwise → onNewPending(PendingNotification) + local notification shown
  │
  ├─ App backgrounded, user taps system notification
  │     → FirebaseMessaging.onMessageOpenedApp → _handleNotificationOpened → _openConversationAndClearAll
  │
  └─ App terminated, user taps system notification (cold start)
        → initialize()'s getInitialMessage() → _handleNotificationOpened → _openConversationAndClearAll
```

## Dependencies

- `firebase_core`, `firebase_messaging`, `flutter_local_notifications` — new pubspec dependencies (see [[../../_Shared/frontend/pubspec|pubspec]])
- [[push_notification_provider|push_notification_provider.dart]] — Riverpod wiring, `NotificationBarNotifier` callbacks
- [[active_conversation_tracker|active_conversation_tracker.dart]] — suppresses redundant banners for the open conversation
- [[../../_Shared/frontend/app_router|app_router.dart]] — `rootNavigatorKey` for navigation with no `BuildContext`
- [[../../04_Home/frontend/home_routes|home_routes]] — `HomeRoutes.conversationPath`
- `go_router` — `GoRouter.of(context).go(...)`
- Backend: `POST`/`DELETE api/device-token` (see [[../backend/DeviceTokenController|DeviceTokenController]])

## Notes

- Registration/unregistration requests are sent with `Options(extra: {'silent': true})` — presumably read by a Dio interceptor elsewhere to suppress default error UI/logging for these best-effort background calls.
- All network/token calls are wrapped in try/catch and swallow failures — push notifications must never block app usage (login, logout, or normal chat flow).
- `initialize()` should run once the app has a mounted router (so tap navigation has somewhere to go) — called from `HomeScreen.initState`, not `main()`.
