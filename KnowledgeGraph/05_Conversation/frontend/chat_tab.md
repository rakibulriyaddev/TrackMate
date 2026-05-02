---
title: chat_tab.dart
type: file
dart_path: lib/features/chat/presentation/screens/tabs/chat_tab.dart
---

# chat_tab.dart

## Purpose

The Chat tab inside `ConversationScreen`. Displays the message list, polls every 5 seconds for new messages, handles sending, and manages read state — scrolling to the first unread message on open and marking everything as read once the user reaches the bottom.

## Key Class

**`ChatTab`** — `ConsumerStatefulWidget`

| Param | Type | Description |
|-------|------|-------------|
| `conversationId` | `String` | Used as the key for `messagesProvider` |
| `title` | `String` | Conversation name (display only) |
| `senderAvatars` | `Map<String, String?>` | Optional photo URLs keyed by userId (currently unused — avatars fall back to initials) |
| `initialUnreadCount` | `int` | Unread count at open time; drives the initial scroll target |
| `lastReadMessageOrder` | `int` | The highest `order` the user has already read; first unread = `lastReadMessageOrder + 1` |

## State (`_ChatTabState`)

| Field | Type | Purpose |
|-------|------|---------|
| `_messageController` | `TextEditingController` | Input bar text |
| `_scrollController` | `ScrollController` | List scroll — drives both initial positioning and bottom detection |
| `_messageKeys` | `Map<int, GlobalKey>` | One `GlobalKey` per message `order`; used by `Scrollable.ensureVisible` to pin the first unread to the top of the viewport |
| `_sending` | `bool` | Disables send button during in-flight request |
| `_didInitialScroll` | `bool` | Ensures the initial-scroll logic fires exactly once |
| `_hasReachedBottom` | `bool` | Prevents `_markAsRead()` from being called multiple times during a scroll deceleration |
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
Calls `chatApiClientProvider.markAsRead(conversationId)` then invalidates `conversationListProvider` so the home screen badge updates. Errors are silently ignored — non-critical.

### `_onScroll()`
Scroll listener registered in `initState`. Once `pos.pixels >= pos.maxScrollExtent - 40` (within 40 px of the end), sets `_hasReachedBottom = true` and calls `_markAsRead()`. The guard prevents repeated calls during scroll deceleration.

### `_scrollToBottom({bool animated})`
Scrolls the `ListView` to `maxScrollExtent`. Uses `animateTo` (220 ms easeOut) when animated, `jumpTo` on first load.

## Initial Scroll Logic (Data Flow)

```
messages arrive (first time)
│
├─ initialUnreadCount == 0
│    → jumpTo(maxScrollExtent)   [existing behaviour]
│    → _hasReachedBottom = true
│    → _markAsRead()
│
└─ initialUnreadCount > 0
     Step A (postFrameCallback 1):
       approxOffset = (firstUnreadIndex / messages.length) * maxExtent
       jumpTo(approxOffset)      ← gets target item into viewport
     Step B (postFrameCallback 2):
       key = _messageKeys[lastReadMessageOrder + 1]
       Scrollable.ensureVisible(key, alignment: 0.0)  ← pins it to top
     Mark as read deferred until user scrolls to bottom (_onScroll)
```

The two-callback approach is required because `ListView.builder` is lazy — the target item is not in the DOM until the viewport reaches it.

## Message Grouping

Messages are grouped into visual "runs" — consecutive messages from the same sender:
- `isFirstInRun` → shows sender label above the bubble (for others' messages)
- `isLastInRun` → shows the avatar below the bubble and rounds the bubble's tail corner

## Timestamp Dividers

`_TimestampDivider` is injected before the first message of each new day. Labels: "Today", "Yesterday", or `dd/mm/yyyy`.

## System Messages

When `m.isSystem == true`, `itemBuilder` skips the run-grouping logic entirely and returns a `_SystemMessageRow` instead of a `_MessageRow`. System messages are rendered centered, italic, muted color (`_C.textTertiary`), with no avatar or sender label.

## GlobalKey Assignment

Each item returned by `itemBuilder` is wrapped in `KeyedSubtree(key: _messageKeys[m.order])`. Keys are lazily created via `_messageKeys.putIfAbsent(m.order, () => GlobalKey())` and cleared in `dispose()`.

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
- [[../../../../home/data/social_data_provider]] — `conversationListProvider` (invalidated after mark-as-read)
