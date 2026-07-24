---
title: SendMessageRequest.cs
type: file
cs_path: TrackMate.Domain/DTOs/SendMessageRequest.cs
---

# SendMessageRequest.cs

## `SendMessageRequest`

Request body for `POST /api/chat/{conversationId}/messages`.

| Property | Type |
|----------|------|
| `Text` | `string` (required) |
| `ReplyToMessageId` | `string?` — id of the message being replied to, if any |
