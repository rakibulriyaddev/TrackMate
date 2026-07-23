---
title: conversation_item.dart
type: file
dart_path: lib/features/home/domain/models/conversation_item.dart
---

# conversation_item.dart

## Purpose

Value object representing a single row in the home conversation list, as returned by `GET /api/social/conversations`.

## Key Class

**`Conversation`** — `const` constructor, all fields final.

## Fields

| Field | Type | Description |
|-------|------|-------------|
| `conversationId` | `String` | MongoDB conversation ID |
| `title` | `String` | Display name (DM: other user's name; Group: group name) |
| `photoUrl` | `String?` | DM: the other user's profile photo. Group: always `null`. Rendered by the conversation tile ([[home_screen]]) and the chat header/message avatars ([[../../../chat/presentation/screens/conversation_screen\|conversation_screen]]) with an initial-letter fallback when null. |
| `lastMessagePreview` | `String?` | Truncated text of the last message |
| `unreadCount` | `int` | Number of unread messages for this user |
| `lastReadMessageOrder` | `int` | The highest message `order` the user has read. Forwarded to `ChatTab` so it can scroll to the first unread message (`order == lastReadMessageOrder + 1`). |
| `totalMessages` | `int` | Total message count in the conversation |
| `updatedAt` | `DateTime` | Timestamp of last activity |
| `isMuted` | `bool` | Whether notifications are muted |
| `isPinned` | `bool` | Whether pinned to top of list |
| `isArchived` | `bool` | Whether archived |
| `isGroup` | `bool` | `true` for group conversations; `false` for DMs |
| `groupId` | `String?` | The MongoDB group ID (only set when `isGroup == true`) |
| `peerLastLocationAt` | `DateTime?` | DM: the peer's last location fix. Group or never-shared: `null`. Drives `isActive`. |
| `peerLastReadMessageOrder` | `int?` | DM: the peer's own read cursor (their `LastReadMessageOrder`). `null` for groups. Forwarded to `ChatTab` as the initial "seen" watermark for the caller's own outgoing messages — see [[../../../chat/presentation/screens/tabs/chat_tab\|chat_tab.dart]]'s message-status-tick logic. |

## Computed Properties

| Property | Returns | Description |
|----------|---------|-------------|
| `hasUnread` | `bool` | `unreadCount > 0` |
| `avatarInitial` | `String` | First character of `title`, uppercased. Used for the initials avatar. |
| `isActive` | `bool` | `true` if `peerLastLocationAt` is non-null and within the last minute — a present-but-stale location does not count. Drives the green/gray dot on the conversation tile's avatar in [[home_screen]] (groups never show it: `!conversation.isGroup && conversation.isActive`). |

## Factory

`Conversation.fromJson(Map<String, dynamic>)` — null-safe; defaults `unreadCount`/`lastReadMessageOrder`/`totalMessages` to 0, `updatedAt` to `DateTime.now()`, booleans to `false`. `peerLastReadMessageOrder` stays nullable (no default) — parsed straight from `json['peerLastReadMessageOrder'] as int?`, matching the backend's `UserConversationDto.PeerLastReadMessageOrder`.

## Dependencies

- Created by [[../../data/social_api_client]]
- Consumed by [[../../../presentation/screens/home_screen]], [[../../../../../../features/chat/presentation/screens/conversation_screen]]
