---
title: chat_tab.dart
type: file
dart_path: lib/features/chat/presentation/screens/tabs/chat_tab.dart
---

# chat_tab.dart

## Purpose

The Chat tab inside `ConversationScreen`. Displays the message list, polls every 5 seconds for new messages, handles sending, and marks messages as read on first load.

## Key Class

**`ChatTab`** — `ConsumerStatefulWidget`

| Param | Type | Description |
|-------|------|-------------|
| `conversationId` | `String` | Used as the key for `messagesProvider` |
| `title` | `String` | Conversation name (display only) |
| `senderAvatars` | `Map<String, String?>` | Optional photo URLs keyed by userId (currently unused — avatars fall back to initials) |

## State (`_ChatTabState`)

| Field | Type | Purpose |
|-------|------|---------|
| `_messageController` | `TextEditingController` | Input bar text |
| `_scrollController` | `ScrollController` | List scroll — auto-scrolls to bottom |
| `_sending` | `bool` | Disables send button during in-flight request |
| `_didInitialScroll` | `bool` | Ensures one-time scroll-to-bottom on first data load |
| `_pollTimer` | `Timer?` | `Timer.periodic(5s)` → `ref.invalidate(messagesProvider)` |

## Key Methods

### `_sendMessage()`
1. Reads trimmed text; aborts if empty.
2. Sets `_sending = true`, clears the input field.
3. Calls `chatApiClientProvider.sendMessage(conversationId, text)`.
4. Invalidates `messagesProvider` to trigger a re-fetch.
5. Waits 100 ms then scrolls to bottom.
6. On error: shows a floating `SnackBar`.

### `_markAsRead()`
Calls `chatApiClientProvider.markAsRead(conversationId)`. Errors are silently ignored — non-critical.

### `_scrollToBottom({bool animated})`
Scrolls the `ListView` to `maxScrollExtent`. Uses `animateTo` when animated, `jumpTo` on first load.

## Message Grouping

Messages are grouped into visual "runs" — consecutive messages from the same sender:
- `isFirstInRun` → shows sender label above the bubble (for others' messages)
- `isLastInRun` → shows the avatar below the bubble and rounds the bubble's tail corner

## Timestamp Dividers

`_TimestampDivider` is injected before the first message of each new day. Labels: "Today", "Yesterday", or `dd/mm/yyyy`.

## System Messages

When `m.isSystem == true`, `itemBuilder` skips the run-grouping logic entirely and returns a `_SystemMessageRow` instead of a `_MessageRow`. System messages are rendered centered, italic, muted color (`_C.textTertiary`), with no avatar or sender label.

## Sub-Widgets

| Widget | Purpose |
|--------|---------|
| `_InputBar` | Text field + animated send button; listens for text changes to show/hide send |
| `_SystemMessageRow` | Centered, italic, muted-text row for system events (group created, member added) |
| `_MessageRow` | Lays out a bubble left (others) or right (me) with avatar |
| `_Bubble` | Message bubble with asymmetric border-radius based on run position |
| `_Avatar` | 28×28 circle — photo URL or initials fallback |
| `_TimestampDivider` | Day separator between message groups |
| `_LoadingState` | Small spinner |
| `_ErrorState` | wifi_off icon + "Try again" link |
| `_EmptyState` | "No messages yet / Say hello 👋" |

## Bubble Colors

| Sender | Background | Text |
|--------|-----------|------|
| Me | `#111111` | white |
| Others | `#FFFFFF` | `#111111` |

## Dependencies

- [[../../../../auth/presentation/providers/auth_provider]] — `authStateProvider` (for current userId)
- [[../../../data/chat_messages_provider]] — `messagesProvider`, `chatApiClientProvider`
- [[../../../domain/chat_message]] — `ChatMessage`
