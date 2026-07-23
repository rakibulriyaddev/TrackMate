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
| `Title` | `string` | DM: other user's resolved display name. Group: group name. |
| `PhotoUrl` | `string?` | DM: the other user's profile photo. Group: always `null` (no group-avatar feature yet). Populated via `SocialController.GetPhotoMapAsync`. |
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
| `PeerLastLocationAt` | `DateTime?` | DM: the peer's last `UserLocation.LastUpdated`, or `null` if never shared. Group: always `null`. Populated only by `GetConversations()` (not by `ToUserConversationDto()`, which backs `StartDm` — a brand-new DM has no location data worth a round trip yet). |
| `PeerLastReadMessageOrder` | `int?` | DM: the peer's own `UserConversation.LastReadMessageOrder` — the highest message order *they've* read. `null` for groups (`IsGroup == true` always forces this to `null`, even if a value was passed in). Used by the client to derive the initial "seen" state on the caller's own outgoing messages (`message.order <= PeerLastReadMessageOrder` → seen); live updates after that come from `ChatController.MarkAsRead`'s `MessagesRead` broadcast instead of a refetch. Populated by both `GetConversations()` (from the peer's `UserConversation` row, same reverse-lookup as `PhotoUrl`/`PeerLastLocationAt`) and `ToUserConversationDto()`/`StartDm` (`0` for a brand-new DM, or the existing peer `UserConversation`'s value when the DM already existed). |

## Notes

- `LastReadMessageOrder` was added alongside `UnreadCount` so the client has enough information to identify the exact first unread message (`order == LastReadMessageOrder + 1`) without needing a separate API call.
- Both fields are populated by `SocialController.ToUserConversationDto()` and the inline mapping in `GetConversations()`.
- `PhotoUrl`/`PeerLastLocationAt` resolution for DMs doesn't need a stored `OtherUserId` — `GetConversations()` finds the peer by looking for the *other* `UserConversation` row sharing the same `ConversationId`, since every DM has exactly two such rows (one per participant).
- `Title` used to be resolved via a restrictive `AuthType.UsernamePassword`-only auth lookup, which produced a raw userId for any Google-OAuth-only account (the only real account type this app creates). Now resolved via `GetNameMapAsync` (prefers `AccountModel.FullName`).
- The client derives an `isActive` bool from `PeerLastLocationAt` (true if pulled within the last minute) to drive the green/gray dot on the conversation list avatar — see [[../frontend/conversation_item|conversation_item.dart]].
