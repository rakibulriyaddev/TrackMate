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
Returns all non-deleted `MessageModel` records for the conversation, ordered by `Order` ascending, mapped to `MessageDto` (including `ReplyToMessageId`/`ReplyToMessageContent` verbatim from the stored model — no re-resolution against the live message on read).

### `POST {conversationId}/messages`
Body: `SendMessageRequest` (`Text`, optional `ReplyToMessageId`)
1. Reads `senderId = TellMe.UserId`.
2. Loads `Conversation` by ID; returns `404` if missing.
3. Increments `conversation.MessageCnt` — this becomes the message's `Order`.
4. Updates `LastMessagePreview` (truncated to 100 chars + "…").
5. If `ReplyToMessageId` is set, loads that `MessageModel` by id and — only if found and it belongs to the same `conversationId` — snapshots its `TextContent` (truncated to 100 chars + "…") into a local `replyToMessageContent`. A `ReplyToMessageId` that fails this lookup (message not found, or belongs to a different conversation) is silently dropped — the new message is saved without any reply reference rather than erroring.
6. Creates `MessageModel` with `Order = MessageCnt`, and `ReplyToMessageId`/`ReplyToMessageContent` set only when step 5's lookup succeeded (denormalised — so quoting still shows correct text even if the original message is later edited or deleted).
7. Saves both `message` and `conversation` (upsert).
8. Looks up the sender's `UserConversation` and sets `LastReadMessageOrder = conversation.MessageCnt` — ensures the sender's own unread count stays 0.
9. Resolves recipients via `GetConversationMemberIdsAsync(conversationId)` (all `UserConversation.UserId` for this conversation, distinct, non-deleted) and broadcasts the `MessageDto` (including the reply fields) to each recipient's personal SignalR channel: `_hubContext.Clients.Groups(memberIds).SendAsync("NewMessage", dto)`.
10. **Push notification (best-effort)** — wrapped in its own `try/catch` so a push failure never breaks message sending: excludes the sender from `memberIds`, looks up any recipient's `UserConversation` for the conversation title/`IsGroup` flag, and calls [[IPushNotificationService]]`.SendNewMessagePushAsync(recipientIds, conversationId, conversationTitle, senderName, preview, isGroup)`. No-ops if there are no other recipients.
11. Returns the new `MessageDto`.

**Only this endpoint sends pushes.** System/group-event messages (posted by `SocialController` — see [[../../04_Home/backend/SocialController|SocialController]]) intentionally do not trigger a push, even though they go through the same `MessageModel` path elsewhere.

### `PUT {conversationId}/read`
1. Loads `Conversation` (for its `MessageCnt`).
2. Derives `UserConversation` ID: `$"{userId}/{conversationId}".ChecksumId()`.
3. Sets `userConversation.LastReadMessageOrder = conversation.MessageCnt` and `LastReadAt = UtcNow`.
4. Saves, then broadcasts `Clients.Groups(memberIds).SendAsync("MessagesRead", new { conversationId, userId, lastReadMessageOrder })` to every conversation member (same `GetConversationMemberIdsAsync` helper `SendMessage` uses) — lets the *other* participant's client flip their own outgoing messages' ticks to "seen" live, without waiting for a `GetConversations` refetch.
5. Returns `204 No Content`.

This is the live half of the message-status-ticks feature — see **Message Status Ticks** below.

## Unread Count Formula

```
UnreadCount = Conversation.MessageCnt - UserConversation.LastReadMessageOrder
```

## Private Helpers

- `GetConversationMemberIdsAsync(conversationId)` — queries all non-deleted `UserConversation` rows for the conversation, returns distinct `UserId`s. Used as the broadcast target list for `Clients.Groups(...)` since [[ChatHub]] connections are grouped by `UserId`, not by conversation.

## Message Status Ticks

Sent/delivered/seen ticks (Flutter chat bubbles, see [[../frontend/chat_tab|chat_tab.dart]]) are derived entirely client-side — no per-message status is persisted. Two live signals feed them, both ephemeral:

- **Seen** — this endpoint's `MessagesRead` broadcast (above) carries the reader's new `LastReadMessageOrder`. The sender's client compares `message.order <= peerLastReadMessageOrder` to flip ticks to seen. The *initial* value of `peerLastReadMessageOrder` (for messages sent before the current session, or before the peer's next read) comes from `UserConversationDto.PeerLastReadMessageOrder`, populated by [[../../04_Home/backend/SocialController|SocialController]]'s `GetConversations`/`StartDm` — nothing added to this controller for that part.
- **Delivered** — a real ack round-trip over [[ChatHub]], not tracked here at all: the recipient's client calls `ChatHub.AckDelivered(...)` as soon as it receives `NewMessage` live, and the hub relays `MessageDelivered` straight back to the sender's personal group. See [[ChatHub]] for the hub side.

Groups intentionally stay sent-only — a `MarkAsRead` from one member isn't "everyone saw it", and there's no per-member read state exposed for groups (`UserConversationDto.PeerLastReadMessageOrder` is always `null` for `IsGroup == true`). The Flutter client gates on an `isGroup` flag to ignore `MessagesRead`/`MessageDelivered` entirely for group conversations rather than trying to interpret them.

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
