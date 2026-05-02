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
| `LastReadMessageOrder` | `int` | The highest message `Order` the user has read. Used by the client to scroll to the first unread message. |
| `TotalMessages` | `int` | `Conversation.MessageCnt` |
| `UpdatedAt` | `DateTime` | Last activity timestamp |
| `IsMuted` | `bool` | Notification mute |
| `IsPinned` | `bool` | Pinned to top |
| `IsArchived` | `bool` | Archived flag |
| `IsGroup` | `bool` | `true` for group conversations |
| `GroupId` | `string?` | Set when `IsGroup == true` |

## Notes

- `LastReadMessageOrder` was added alongside `UnreadCount` so the client has enough information to identify the exact first unread message (`order == LastReadMessageOrder + 1`) without needing a separate API call.
- Both fields are populated by `SocialController.ToUserConversationDto()` and the inline mapping in `GetConversations()`.
