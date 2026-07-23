---
title: ChatController.cs
type: file
cs_path: TrackMate.Api/Controllers/ChatController.cs
---

# ChatController.cs

## Purpose

Manages chat messages within a conversation. Uses `IDatabaseContext` directly (no service layer) and `IHubContext<ChatHub>` to push real-time notifications via SignalR. Caller identity comes from `TellMe.UserId` (populated by `RequestContextMiddleware`).

## Route

`api/chat` (`[Route("api/[controller]")]`)

## Endpoints

| Method | Route | Auth | Description |
|--------|-------|------|-------------|
| `GET` | `{conversationId}/messages` | None | All messages for a conversation, sorted by `Order` |
| `POST` | `{conversationId}/messages` | `[Authorize]` | Send a message |
| `PUT` | `{conversationId}/read` | `[Authorize]` | Mark all messages as read |

### `GET {conversationId}/messages`
Returns all non-deleted `MessageModel` records for the conversation, ordered by `Order` ascending, mapped to `MessageDto`.

### `POST {conversationId}/messages`
Body: `SendMessageRequest` (`Text`)
1. Reads `senderId = TellMe.UserId`.
2. Loads `Conversation` by ID; returns `404` if missing.
3. Increments `conversation.MessageCnt` — this becomes the message's `Order`.
4. Updates `LastMessagePreview` (truncated to 100 chars + "…").
5. Creates `MessageModel` with `Order = MessageCnt`.
6. Saves both `message` and `conversation` (upsert).
7. Looks up the sender's `UserConversation` and sets `LastReadMessageOrder = conversation.MessageCnt` — ensures the sender's own unread count stays 0.
8. Resolves recipients via `GetConversationMemberIdsAsync(conversationId)` (all `UserConversation.UserId` for this conversation, distinct, non-deleted) and broadcasts the `MessageDto` to each recipient's personal SignalR channel: `_hubContext.Clients.Groups(memberIds).SendAsync("NewMessage", dto)`.
9. **Push notification (best-effort)** — wrapped in its own `try/catch` so a push failure never breaks message sending: excludes the sender from `memberIds`, looks up any recipient's `UserConversation` for the conversation title/`IsGroup` flag, and calls [[IPushNotificationService]]`.SendNewMessagePushAsync(recipientIds, conversationId, conversationTitle, senderName, preview, isGroup)`. No-ops if there are no other recipients.
10. Returns the new `MessageDto`.

**Only this endpoint sends pushes.** System/group-event messages (posted by `SocialController` — see [[../../04_Home/backend/SocialController|SocialController]]) intentionally do not trigger a push, even though they go through the same `MessageModel` path elsewhere.

### `PUT {conversationId}/read`
1. Loads `Conversation` (for its `MessageCnt`).
2. Derives `UserConversation` ID: `$"{userId}/{conversationId}".ChecksumId()`.
3. Sets `userConversation.LastReadMessageOrder = conversation.MessageCnt` and `LastReadAt = UtcNow`.
4. Saves and returns `204 No Content`.

## Unread Count Formula

```
UnreadCount = Conversation.MessageCnt - UserConversation.LastReadMessageOrder
```

## Private Helpers

- `GetConversationMemberIdsAsync(conversationId)` — queries all non-deleted `UserConversation` rows for the conversation, returns distinct `UserId`s. Used as the broadcast target list for `Clients.Groups(...)` since [[ChatHub]] connections are grouped by `UserId`, not by conversation.

## Notes

- The sender-read fix (step 7 of `SendMessage`) is guarded by `if (senderUc != null)` to handle edge cases where the `UserConversation` document hasn't been created yet.
- `MarkAsRead` always marks the entire conversation as read (sets `LastReadMessageOrder` to `MessageCnt`). There is no partial/per-message marking.
- Broadcasting to the sender's own `UserId` group too (they're a member of their own conversation) is harmless — the client dedupes incoming `NewMessage` events against its already-appended optimistic message by `id`.

## Dependencies

- [[../../TrackMate.Application/Interfaces/IDatabaseContext]]
- [[ChatHub]] — `IHubContext<ChatHub>` for real-time broadcast
- [[IPushNotificationService]] — FCM push after a successful send
- [[../../TrackMate.Domain/Context/TellMe]]
- [[../../TrackMate.Domain/Models/MessageModel]] — `MessageModel`, `Conversation`, `UserConversation`, `MessageType`
- [[../../TrackMate.Domain/DTOs/MessageDto]], [[../../TrackMate.Domain/DTOs/SendMessageRequest]]
- [[../../TrackMate.Domain/Extensions/ChecksumExtension]] — `ChecksumId()`
