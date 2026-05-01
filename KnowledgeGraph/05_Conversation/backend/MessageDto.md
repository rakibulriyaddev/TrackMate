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
| `Id` | `string` | `ChecksumId("{conversationId}/{order}")` |
| `ConversationId` | `string` | Parent conversation |
| `SenderId` | `string` | Author's user ID |
| `Order` | `int` | Sequential position (1-based counter) |
| `Text` | `string?` | Message text (null for non-text types) |
| `SentAt` | `DateTime` | UTC send timestamp |
