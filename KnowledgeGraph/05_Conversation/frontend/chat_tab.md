---
title: chat_tab.dart
type: file
dart_path: lib/features/chat/presentation/screens/tabs/chat_tab.dart
---

# chat_tab.dart

## Purpose

The chat panel inside `ConversationScreen`. Renders a scrollable message list, an input bar, and handles polling, sending, and the initial scroll-to-first-unread behaviour.

## Key Classes / Functions

- **`ChatTab`** (`ConsumerStatefulWidget`) — Accepts `conversationId`, `title`, `senderAvatars`, `initialUnreadCount`, and `lastReadMessageOrder`
- **`_ChatTabState`** — Owns scroll controller, message keys map, send state, poll timer, and initial-scroll flag
- **`_InputBar`** — Stateful send bar; animates opacity based on whether text is present; shows a spinner while `_sending`
- **`_MessageRow`** — Renders a single message bubble (mine vs theirs), avatar, and optional sender label
- **`_Bubble`** — Chat bubble with context-aware corner rounding (flat corner on last message in a run)
- **`_TimestampDivider`** — Date separator ("Today", "Yesterday", or `dd/mm/yyyy`)
- **`_SystemMessageRow`** — Centered italic text for system events
- **`_Avatar`** — 28 px circle; shows a `photoUrl` network image or first-initial fallback

## Data Flow / Sequence

```
initState
  └─ Timer.periodic(5s) → ref.invalidate(messagesProvider(conversationId))

build
  └─ ref.watch(messagesProvider(conversationId))
       ├─ loading → _LoadingState
       ├─ error   → _ErrorState (retry invalidates provider)
       └─ data    → ListView.builder
            └─ first build (initialUnreadCount > 0)?
                 Step A: jumpTo approxOffset  (force items to build)
                 Step B: Scrollable.ensureVisible(firstUnread, alignment: 0.0)
                         → _markAsRead()
               (no unread) → _scrollToBottom(animated: false) → _markAsRead()

_sendMessage
  → ChatApiClient.sendMessage(conversationId, text)
  → ref.invalidate(messagesProvider) + ref.invalidate(conversationListProvider)
  → _scrollToBottom()

_markAsRead
  → ChatApiClient.markAsRead(conversationId)   [silent]
  → ref.invalidate(conversationListProvider)
```

## Dependencies

- [[chat_messages_provider]] — `messagesProvider(conversationId)`
- [[chat_api_client]] — `chatApiClientProvider`; `sendMessage`, `markAsRead`
- [[chat_message]] — `ChatMessage` value object
- [[social_data_provider]] — `conversationListProvider` (invalidated on send/read)
- [[auth_provider]] — `authStateProvider` for current user ID

## Notes

Initial scroll uses two nested `addPostFrameCallback` calls because the first jump forces the target item to render; only then can `Scrollable.ensureVisible` locate its `GlobalKey`. Message keys are stored in `Map<int, GlobalKey>` keyed by `message.order` (not index) so they survive list reorders. The `silent: true` extra on `getMessages` and `markAsRead` suppresses the global SnackBar for background polling errors.
