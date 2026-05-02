---
title: 05_Conversation/frontend/
type: index
---

# 05_Conversation / frontend

Chat UI layer: a tabbed screen with Chat and Map tabs, a real-time message provider backed by SignalR, and the `ChatMessage` value object.

## Files

| Name | Layer | Purpose |
|------|-------|---------|
| [[chat_api_client]] | Data | Dio HTTP client for `/api/chat/*` endpoints (`getMessages`, `sendMessage`, `markAsRead`) |
| [[chat_messages_provider]] | Data | `AsyncNotifierProvider` — loads messages on open; `append()` inserts real-time SignalR messages without re-fetching |
| [[chat_message]] | Domain | Value object: `id`, `conversationId`, `senderId`, `senderName`, `order`, `text`, `sentAt`, `isSystem` |
| [[conversation_screen]] | Presentation | Tab container — hosts `ChatTab` and `MapTab`; receives `conversationId` from router |
| [[chat_tab]] | Presentation | Scrollable message list; SignalR subscription for live delivery; send-message input; scroll-to-first-unread on open |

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

## Dependencies
- [[_Shared/frontend/signal_r_service|signal_r_service]] — `SignalRService.onNewMessage` stream
- [[_Shared/frontend/signal_r_provider|signal_r_provider]] — `signalRServiceProvider`
- [[03_Entry/frontend/auth_api_client|auth_api_client]] — shared Dio instance
- [[06_Map/frontend/map_tab|map_tab]] — second tab hosted inside `ConversationScreen`
