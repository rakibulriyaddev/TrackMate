---
title: features/chat/
type: index
---

# features/chat/

Handles message fetching, sending, polling, and the dual-tab (Chat + Map) conversation view.

## Files

| File | Layer | Purpose |
|------|-------|---------|
| [[data/chat_api_client\|data/chat_api_client]] | Data | Dio HTTP client for messages (get, send, mark-as-read) |
| [[data/chat_messages_provider\|data/chat_messages_provider]] | Data | Riverpod providers for `ChatApiClient` and `messagesProvider` |
| [[domain/chat_message\|domain/chat_message]] | Domain | `ChatMessage` value object |
| [[presentation/screens/conversation_screen\|presentation/screens/conversation_screen]] | Presentation | Tab container with Chat + Map tabs and appbar |
| [[presentation/screens/tabs/chat_tab\|presentation/screens/tabs/chat_tab]] | Presentation | Message list, input bar, polling, send logic |
| [[presentation/screens/tabs/map_tab\|presentation/screens/tabs/map_tab]] | Presentation | Live map with member pins and location sharing |

## Data Flow

```
ConversationScreen
  ├─ ChatTab
  │    ├─ messagesProvider (FutureProvider) → ChatApiClient.getMessages()
  │    ├─ _pollTimer every 5s → invalidate messagesProvider
  │    └─ _sendMessage() → ChatApiClient.sendMessage() → invalidate
  └─ MapTab
       ├─ _pollTimer every 10s → SocialApiClient.getGroup()
       └─ _locationTimer every 15s → SocialApiClient.updateLocation()
```
