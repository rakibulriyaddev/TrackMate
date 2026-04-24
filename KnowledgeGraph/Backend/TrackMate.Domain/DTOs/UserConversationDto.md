---
title: UserConversationDto.cs
type: file
cs_path: TrackMate.Domain/DTOs/UserConversationDto.cs
---

# UserConversationDto.cs

## `UserConversationDto`

A single row in the conversation list. Returned by `GET /api/social/conversations` and `POST /api/social/conversations/dm`.

| Property | Type | Description |
|----------|------|-------------|
| `ConversationId` | `string` | The MongoDB conversation ID |
| `Title` | `string` | DM: other user's username. Group: group name. |
| `LastMessagePreview` | `string?` | Last message truncated to ~100 chars |
| `UnreadCount` | `int` | `Conversation.MessageCnt - UserConversation.LastReadMessageOrder` |
| `TotalMessages` | `int` | `Conversation.MessageCnt` |
| `UpdatedAt` | `DateTime` | Last activity timestamp |
| `IsMuted` | `bool` | Notification mute |
| `IsPinned` | `bool` | Pinned to top |
| `IsArchived` | `bool` | Archived flag |
| `IsGroup` | `bool` | `true` for group conversations |
| `GroupId` | `string?` | Set when `IsGroup == true` |
