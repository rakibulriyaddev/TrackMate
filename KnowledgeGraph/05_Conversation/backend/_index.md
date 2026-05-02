---
title: 05_Conversation/backend/
type: index
---

# 05_Conversation / backend

Message read/write API. All endpoints are under `/api/chat`.

## Files

| Name | Purpose |
|------|---------|
| [[ChatController]] | `GET /messages`, `POST /messages` (send), `PUT /read` (mark as read) |
| [[MessageModel]] | MongoDB document: individual message with `order`, `type`, `textContent` |
| [[MessageType]] | Enum: `Text`, `Image`, `Video`, `Audio`, `Document`, `Location` |
| [[Conversation]] | MongoDB document: conversation root — holds `MessageCnt` counter |
| [[UserConversation]] | MongoDB document: per-user inbox entry — read position, mute/pin/archive |
| [[MessageDto]] | Response DTO: `id`, `conversationId`, `senderId`, `order`, `text`, `sentAt`, `isSystem` |
| [[SendMessageRequest]] | Request DTO: `conversationId`, `text` |

## Key Design Decisions
- Message IDs are deterministic MD5 of `"{conversationId}:{order}"` — prevents duplicate inserts on retry (see [[_Shared/backend/ChecksumExtension|ChecksumExtension]])
- `order` is an atomic counter on the `Conversation` document; unread count = `totalMessages - userLastReadOrder`
- System messages (e.g. "Alice added Bob") are posted by `SocialController` (see [[04_Home/backend/SocialController|SocialController]]) using the same `ChatController` message path
- `Conversation` and `UserConversation` documents are defined in [[Conversation]] and [[UserConversation]] respectively; `MessageModel` (the message document) lives alongside them in this feature folder
