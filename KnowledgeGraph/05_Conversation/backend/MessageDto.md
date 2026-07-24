---
title: MessageDto.cs
type: file
cs_path: TrackMate.Domain/DTOs/MessageDto.cs
---

# MessageDto.cs

## `MessageDto`

Single message as returned by `GET /api/chat/{conversationId}/messages` and `POST /api/chat/{conversationId}/messages`.

| Property | Type | Description |
|----------|------|-------------|
| `Id` | `string` (required) | `ChecksumId("{conversationId}/{order}")` |
| `ConversationId` | `string` (required) | Parent conversation |
| `SenderId` | `string` (required) | Author's user ID (or `"system"` for automated messages) |
| `SenderName` | `string` (required) | Resolved display name — `AccountModel.FullName` if set, otherwise `AuthModel.Identifier`. Falls back to `senderId` if lookup fails. |
| `Order` | `int` | Sequential position (1-based counter) |
| `Text` | `string?` | Message text (null for non-text types) |
| `ReplyToMessageId` | `string?` | Id of the quoted message, if this is a reply |
| `ReplyToMessageContent` | `string?` | Denormalised snippet of the quoted message's text (truncated to 100 chars + "…") |
| `SentAt` | `DateTime` | UTC send timestamp |
