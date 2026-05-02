---
title: 05_Conversation/
type: index
---

# 05_Conversation

True real-time chat for direct and group conversations. Messages are delivered instantly via SignalR WebSocket push — HTTP polling has been removed. `ConversationScreen` is a tab container hosting a **Chat tab** (live messages via SignalR) and a **Map tab** (live locations). The Map tab is documented separately in [[06_Map/_index|06_Map]].

## Backend
[[05_Conversation/backend/_index|backend/]] — `ChatController` (send, fetch, mark-read) + `ChatHub` (SignalR hub).

## Frontend
[[05_Conversation/frontend/_index|frontend/]] — `ConversationScreen`, `ChatTab`, `MessagesNotifier` (append-only for real-time), message model.

## Architectural Change (previous → current)
| Concern | Before | After |
|---------|--------|-------|
| Message delivery | `Timer.periodic(5 s)` → `ref.invalidate(messagesProvider)` | SignalR `NewMessage` event → `messagesProvider.notifier.append()` |
| Provider type | `FutureProvider.autoDispose.family` | `AsyncNotifierProvider.autoDispose.family` (enables `append()`) |
| Backend push | None | `IHubContext<ChatHub>.Clients.Group(id).SendAsync("NewMessage", dto)` |

## Cross-links
- Map tab lives in: [[06_Map/_index|06_Map]]
- Entry point from: [[04_Home/_index|04_Home]] (conversation list tap)
- Infrastructure: [[_Shared/_index|_Shared]]
