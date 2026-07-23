---
title: 05_Conversation/frontend/
type: index
---

# 05_Conversation / frontend

Chat UI layer: a tabbed screen with Chat and Map tabs, a real-time message provider backed by SignalR, push notifications for new messages, and the `ChatMessage` value object.

## Files

| Name | Layer | Purpose |
|------|-------|---------|
| [[chat_api_client]] | Data | Dio HTTP client for `/api/chat/*` endpoints (`getMessages`, `sendMessage`, `markAsRead`) |
| [[chat_messages_provider]] | Data | `AsyncNotifierProvider` — loads messages on open; `append()` inserts real-time SignalR messages without re-fetching |
| [[chat_message]] | Domain | Value object: `id`, `conversationId`, `senderId`, `senderName`, `order`, `text`, `sentAt`, `isSystem` |
| [[conversation_screen]] | Presentation | Tab container — hosts `ChatTab` and `MapTab`; receives `conversationId` from router; tracks itself as the active conversation for push suppression |
| [[chat_tab]] | Presentation | Scrollable message list; SignalR subscription for live delivery; send-message input; scroll-to-first-unread on open |
| [[push_notification_service]] | Core service | FCM registration, foreground local-notification display, tap-to-open navigation |
| [[push_notification_provider]] | Core provider | Riverpod wiring for the service singleton + the notification-bar's pending-notification list |
| [[active_conversation_tracker]] | Core service | Tracks which conversationId is on-screen, so a push for that conversation is suppressed |
| [[notification_bar]] | Presentation (Home) | Bell icon + bottom-sheet notification center backed by `notificationBarProvider` — lives under `features/home/presentation/widgets/` |

## Data Flow
```
HomeScreen.initState
    └─ signalRConnectionProvider → SignalRService.connect(token)

ConversationScreen(conversationId)
    ├─ ChatTab
    │    ├─ initState: SignalRService.onNewMessage
    │    │       .where(m.conversationId == id)
    │    │       .listen → messagesProvider(id).notifier.append(m)
    │    └─ watches messagesProvider(conversationId)
    │         ├─ initial load: ChatApiClient.getMessages()
    │         │    → GET /api/chat/{id}/messages → List<ChatMessage>
    │         └─ real-time: append() adds SignalR message to existing state
    │
    └─ MapTab  →  see [[06_Map/frontend/_index|06_Map/frontend]]
```

## Push Notifications
```
ChatController.SendMessage (backend)
    └─ IPushNotificationService.SendNewMessagePushAsync → FCM
          └─ Android system tray / FirebaseMessaging.onMessage (foreground)
                └─ PushNotificationService._handleForegroundMessage
                      ├─ target conversation == ActiveConversationTracker.current → no-op
                      └─ else → notificationBarProvider.add(...) + local notification shown
                            └─ tap → clears tray + navigates via rootNavigatorKey
```
See [[push_notification_service]], [[../backend/PushNotificationService|backend PushNotificationService]], [[../backend/ChatController|backend ChatController]].

## Dependencies
- [[_Shared/frontend/signal_r_service|signal_r_service]] — `SignalRService.onNewMessage` stream
- [[_Shared/frontend/signal_r_provider|signal_r_provider]] — `signalRServiceProvider`
- [[03_Entry/frontend/auth_api_client|auth_api_client]] — shared Dio instance
- [[06_Map/frontend/map_tab|map_tab]] — second tab hosted inside `ConversationScreen`
- [[_Shared/frontend/app_router|app_router]] — `rootNavigatorKey` for push tap-navigation
- Backend: [[../backend/DeviceTokenController|DeviceTokenController]], [[../backend/IPushNotificationService|IPushNotificationService]], [[../backend/PushNotificationService|PushNotificationService]]
