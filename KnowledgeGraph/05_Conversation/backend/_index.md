---
title: 05_Conversation/backend/
type: index
---

# 05_Conversation / backend

Message read/write API. All endpoints are under `/api/chat`.

## Files

| Name | Purpose |
|------|---------|
| [[ChatController]] | `GET /messages`, `POST /messages` (send + SignalR broadcast), `PUT /read` (mark as read) |
| [[ChatHub]] | SignalR hub at `/hubs/chat` — joins each connection to a single group named after its own `UserId` (personal channel, not per-conversation) |
| [[MessageModel]] | MongoDB document: individual message with `order`, `type`, `textContent` |
| [[MessageType]] | Enum: `Text`, `Image`, `Video`, `Audio`, `Document`, `Location` |
| [[Conversation]] | MongoDB document: conversation root — holds `MessageCnt` counter |
| [[UserConversation]] | MongoDB document: per-user inbox entry — read position, mute/pin/archive |
| [[MessageDto]] | Response DTO: `id`, `conversationId`, `senderId`, `senderName`, `order`, `text`, `sentAt` |
| [[SendMessageRequest]] | Request DTO: `conversationId`, `text` |

## Key Design Decisions
- Message IDs are deterministic MD5 of `"{conversationId}:{order}"` — prevents duplicate inserts on retry (see [[_Shared/backend/ChecksumExtension|ChecksumExtension]])
- `order` is an atomic counter on the `Conversation` document; unread count = `totalMessages - userLastReadOrder`
- `SendMessage` broadcasts `MessageDto` via `IHubContext<ChatHub>` after saving — resolves the conversation's member `UserId`s and sends to each one's personal channel (`Clients.Groups(memberIds)`), since hub connections are grouped by `UserId`, not by conversation (this also means a message reaches a recipient regardless of when they joined the conversation relative to their socket connecting — see [[ChatHub]])
- System messages (e.g. "Alice added Bob") are posted by `SocialController` (see [[04_Home/backend/SocialController|SocialController]]) using the same message path
- `Conversation` and `UserConversation` documents are defined in [[Conversation]] and [[UserConversation]] respectively; `MessageModel` (the message document) lives alongside them in this feature folder
