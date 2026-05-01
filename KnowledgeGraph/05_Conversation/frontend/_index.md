---
title: 05_Conversation/frontend/
type: index
---

# 05_Conversation / frontend

Chat UI layer: a tabbed screen with Chat and Map tabs, a polling message provider, and the `ChatMessage` value object.

## Files

| Name | Layer | Purpose |
|------|-------|---------|
| [[chat_api_client]] | Data | Dio HTTP client for `/api/chat/*` endpoints |
| [[chat_messages_provider]] | Data | Riverpod `FutureProvider` — polls messages every 5 s, marks read on open |
| [[chat_message]] | Domain | Value object: `id`, `conversationId`, `senderId`, `order`, `text`, `sentAt`, `isSystem` |
| [[conversation_screen]] | Presentation | Tab container — hosts `ChatTab` and `MapTab`; receives `conversationId` from router |
| [[chat_tab]] | Presentation | Scrollable message list; send-message input; system-message widget; 5 s poll |

## Data Flow
```
ConversationScreen(conversationId)
    ├─ ChatTab
    │    ↓ watches
    │   chatMessagesProvider(conversationId)   ← polls every 5 s
    │    ↓ calls
    │   ChatApiClient.getMessages()
    │    → GET /api/chat/messages?conversationId=...
    │    → List<ChatMessage>
    │
    └─ MapTab  →  see [[06_Map/frontend/_index|06_Map/frontend]]
```

## Dependencies
- [[03_Entry/frontend/auth_api_client|auth_api_client]] — shared Dio instance
- [[06_Map/frontend/map_tab|map_tab]] — second tab hosted inside `ConversationScreen`
