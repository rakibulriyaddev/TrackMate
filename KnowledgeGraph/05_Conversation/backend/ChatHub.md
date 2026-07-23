---
title: ChatHub.cs
type: file
cs_path: TrackMate.Api/Hubs/ChatHub.cs
---

# ChatHub.cs

## Purpose

ASP.NET Core SignalR hub that enables real-time chat. Each connection joins exactly one SignalR group: the caller's own `UserId` — a personal channel, not a per-conversation group. Senders (`ChatController`, `SocialController`) resolve a message's recipient `UserId`s from the DB and broadcast directly to `Clients.Groups(recipientIds)`.

**Why not per-conversation groups (previous design):** joining a group per conversation at connect time only covered conversations that already existed *when the socket connected* — any conversation created afterward (new DM, new group, added to an existing group) was silently invisible to that connection until it reconnected. A per-user channel sidesteps this entirely: the group a connection belongs to never depends on which conversations exist, so delivery is correct regardless of when a conversation was created relative to the connection's lifetime.

## Key Class

**`ChatHub`** — inherits `Hub`, decorated with `[Authorize]`. No constructor dependencies (previously took `IDatabaseContext` to look up conversations — no longer needed).

| Member | Description |
|--------|-------------|
| `OnConnectedAsync()` | Override; joins the connected client to the single group named after its own `UserId` |

## Data Flow / Sequence

```
Client connects to /hubs/chat?access_token=<jwt>
    ↓ JWT validated by OnMessageReceived event (ServiceExtensions)
    ↓ ChatHub.OnConnectedAsync()
         1. Read UserId from Context.User claim "UserId"
         2. Groups.AddToGroupAsync(connectionId, userId)
    ↓ Client is now a member of its own UserId-named group (and only that group)

ChatController.SendMessage(conversationId, text)
    ↓ memberIds = UserConversation rows for conversationId → distinct UserIds
    ↓ _hubContext.Clients.Groups(memberIds).SendAsync("NewMessage", dto)
    ↓ Every recipient's connection(s) — across every conversation they're in — receive it on their personal channel
```

## Notes

- The hub itself does **not** handle message sending — that is done via the REST `POST /api/chat/{id}/messages` endpoint. The hub is receive-only for clients.
- A user logged in on multiple devices has multiple connections in the same `UserId` group — all of them get the broadcast, by design.
- Recipient resolution is now the sender's job, not the hub's: `ChatController` queries `UserConversation` by `conversationId`; `SocialController`'s group-create/bulk-add paths already have `GroupModel.Members` in scope and use that directly instead of an extra query.
- The `access_token` query-string workaround is configured in [[ServiceExtensions]] (`JwtBearerEvents.OnMessageReceived`).

## Dependencies

- [[ChatController]] — resolves conversation members and sends `NewMessage` events via `IHubContext<ChatHub>`
- [[../../04_Home/backend/SocialController|SocialController]] — same pattern for group-create/add-member system messages
- [[ServiceExtensions]] — mounts hub at `/hubs/chat` and configures JWT query-param auth
