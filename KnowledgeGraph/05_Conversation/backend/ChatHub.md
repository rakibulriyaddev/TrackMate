---
title: ChatHub.cs
type: file
cs_path: TrackMate.Api/Hubs/ChatHub.cs
---

# ChatHub.cs

## Purpose

ASP.NET Core SignalR hub that enables real-time chat. On connection it automatically adds the client to every SignalR group that corresponds to the user's active conversations, so `ChatController.SendMessage` can broadcast with a single `Clients.Group(conversationId).SendAsync(...)` call without tracking individual connections.

## Key Class

**`ChatHub`** — inherits `Hub`, decorated with `[Authorize]`.

| Member | Description |
|--------|-------------|
| `_db` | `IDatabaseContext` — used to look up the user's `UserConversation` records |
| `OnConnectedAsync()` | Override; joins the connected client to all their conversation groups |

## Data Flow / Sequence

```
Client connects to /hubs/chat?access_token=<jwt>
    ↓ JWT validated by OnMessageReceived event (ServiceExtensions)
    ↓ ChatHub.OnConnectedAsync()
         1. Read UserId from Context.User claim "UserId"
         2. Load all UserConversation where UserId == caller && !IsDeleted
         3. For each ConversationId → Groups.AddToGroupAsync(connectionId, conversationId)
    ↓ Client is now a member of every conversation group

ChatController.SendMessage(conversationId, text)
    ↓ _hubContext.Clients.Group(conversationId).SendAsync("NewMessage", dto)
    ↓ All connected clients in that group receive the "NewMessage" event
```

## Notes

- The hub itself does **not** handle message sending — that is done via the REST `POST /api/chat/{id}/messages` endpoint. The hub is receive-only for clients.
- Group membership is rebuilt on every new WebSocket connection; there is no persistent group state.
- The `access_token` query-string workaround is configured in [[ServiceExtensions]] (`JwtBearerEvents.OnMessageReceived`).

## Dependencies

- [[../../TrackMate.Application/Interfaces/IDatabaseContext]] — `UserConversation` lookup
- [[ChatController]] — sends `NewMessage` events via `IHubContext<ChatHub>`
- [[ServiceExtensions]] — mounts hub at `/hubs/chat` and configures JWT query-param auth
