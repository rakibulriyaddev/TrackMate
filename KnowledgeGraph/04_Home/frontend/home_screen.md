---
title: home_screen.dart
type: file
dart_path: lib/features/home/presentation/screens/home_screen.dart
---

# home_screen.dart

## Purpose

The root screen of the app. Shows the user's conversation list with All/Unread tabs and appbar actions for starting a DM, creating a group, and logging out (via a 3-dot overflow menu).

## Key Class

**`HomeScreen`** — `ConsumerStatefulWidget`, no params.

## State (`_HomeScreenState`)

| Field | Purpose |
|-------|---------|
| `_tabController` | 2-tab controller (All / Unread) |
| `_signalRSub` | `StreamSubscription<dynamic>?` — listens to `SignalRService.onNewMessage`; on each message, invalidates `conversationListProvider` so the conversation list updates in real time, and (if the message isn't the caller's own) acks live delivery — see below |

## initState Responsibilities

On mount, `_HomeScreenState.initState` performs four one-time setup tasks:
1. **Location upload** — `ref.read(locationUploadServiceProvider).start()` — begins the 30-second background GPS upload loop.
2. **SignalR connect** — `ref.read(signalRConnectionProvider)` — triggers the `FutureProvider` that connects the hub with the current user's token.
3. **Live conversation refresh + delivered ack** — subscribes to `signalRServiceProvider.onNewMessage` and, on every incoming message: calls `ref.invalidate(conversationListProvider)` (unread count/preview update without a manual refresh), then — if `m.senderId != myUserId` — calls `signalRServiceProvider.ackDelivered(m.conversationId, m.id, m.senderId)`. This is deliberately the global listener (not `ChatTab`'s conversation-scoped one) so a message gets acked as "delivered" regardless of whether that conversation's screen happens to be open — see [[../../05_Conversation/frontend/chat_tab|chat_tab.dart]]'s message-status-tick feature and [[../../_Shared/frontend/signal_r_service|signal_r_service.dart]]'s `ackDelivered`.
4. **Push notifications** — `ref.read(pushNotificationServiceProvider).initialize()` sets up the notification channel/permission/listeners once, then `ref.read(pushRegistrationProvider)` activates the auth-driven FCM token registration (see [[../../05_Conversation/frontend/push_notification_provider|push_notification_provider]]) — mirrors the SignalR connect/disconnect lifecycle immediately above it.

`_signalRSub` is cancelled in `dispose()`.

## Key Methods

### `_createGroup(context, nameController)`
1. Reads name from `nameController`.
2. Calls `client.createGroup(name: name)`.
3. Invalidates `conversationListProvider`.
4. Pops the bottom sheet modal.

### `_filterItems(items, {unreadOnly})`
If `unreadOnly`, keeps only `hasUnread` items; otherwise returns items unchanged. (Search filtering was removed — see Notes.)

## Layout

```
Scaffold
  AppBar
    ├─ TrackMate logo + title
    └─ Actions: [Add DM] [Create Group] [⋮ overflow menu → Logout]
  Body Column
    ├─ ValueListenableBuilder<bool>(locationAvailableNotifier) → _LocationOffBanner or SizedBox.shrink()
    ├─ _SegmentedTabBar (All / Unread)
    └─ Expanded → asyncItems.when(...)
         └─ TabBarView (physics: NeverScrollableScrollPhysics)
              ├─ _ConversationList(all items)
              └─ _ConversationList(unread only)
```

`TabBarView.physics` is explicitly `NeverScrollableScrollPhysics` (previously unset/default-swipeable) — swiping the list no longer switches between All/Unread; only tapping `_SegmentedTabBar` does. Same fix applied to [[../../05_Conversation/frontend/conversation_screen|conversation_screen.dart]]'s Chat/Map tabs, so Android's native back gesture isn't fighting a tab-swipe gesture on either screen.

## Sub-Widgets

| Widget | Purpose |
|--------|---------|
| `_LocationOffBanner` | Non-blocking, **non-dismissing** reminder — "Location is off — others can't see you" + Enable tap target wired to [[../../_Shared/frontend/location_status_service\|location_status_service]]'s `attemptEnableLocation()`. Shown only while `locationAvailableNotifier` is `false`; home is never blocked by it, only reminded. |
| `_SegmentedTabBar` | Pill-style `TabBar` inside a rounded container |
| `_ConversationList` | `RefreshIndicator` + `ListView` of tiles |
| `_ConversationTile` | Single row: avatar (`conversation.photoUrl` via `Image.network`, falling back to `_ConversationAvatarInitial` when null/on load error), title, preview, unread badge. DMs also get a green/gray presence dot bottom-right of the avatar, shown only when `!conversation.isGroup && conversation.isActive` (see [[../../domain/models/conversation_item\|conversation_item.dart]]'s `isActive`/`peerLastLocationAt`) — groups never show it. |
| `_ErrorState` | wifi_off icon + Retry button |
| `_CreateGroupSheet` | Modal bottom sheet with group name input |

## Navigation

- Tap conversation tile → `context.push(conversationPath(id), extra: conversation)`
- Add DM → `context.push(HomeRoutes.addConversation)`
- Logout → tap `PopupMenuButton` (⋮) in appbar actions → select "Logout" → `ref.read(pushNotificationServiceProvider).unregisterForUser()` (best-effort: deletes the local FCM token and tells the backend to drop it) → `authStateProvider.notifier.logout()` → `context.go(AuthRoutes.login)`

## AppBar Actions

`AppBar.actions` is just the `PopupMenuButton` (⋮) overflow menu — the `NotificationBell()` bell/badge icon that used to precede it was removed per user request (see [[../../05_Conversation/frontend/notification_bar|notification_bar]], now a deleted file).

## Dependencies

- [[../../data/social_data_provider]] — `socialApiClientProvider`, `conversationListProvider`
- [[../../domain/models/conversation_item]] — `Conversation`
- [[../../home_routes]] — `HomeRoutes`
- [[../../../../features/auth/presentation/providers/auth_provider]] — `authStateProvider`; also read for the caller's own `userId` in the `onNewMessage` listener, to skip acking delivery of the caller's own messages
- [[../../../../features/auth/auth_routes]] — `AuthRoutes`
- [[../../../../core/providers/signal_r_provider]] — `signalRConnectionProvider`, `signalRServiceProvider`
- [[../../../../core/services/location_upload_service]] — `locationUploadServiceProvider`
- [[../../../../core/services/location_status_service]] — `locationAvailableNotifier`, `attemptEnableLocation()` (drives `_LocationOffBanner`)
- [[../../../../core/providers/push_notification_provider]] — `pushNotificationServiceProvider`, `pushRegistrationProvider`

## Notes

Conversation search (search bar + `_searchQuery` filter) and the standalone `_AppBarIconButton` widget were removed. Logout, previously a standalone appbar icon, now lives inside a `PopupMenuButton` (⋮) alongside future overflow actions.
