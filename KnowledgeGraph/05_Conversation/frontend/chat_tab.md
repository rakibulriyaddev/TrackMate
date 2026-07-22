---
title: chat_tab.dart
type: file
dart_path: lib/features/chat/presentation/screens/tabs/chat_tab.dart
---

# chat_tab.dart

## Purpose

The chat panel inside `ConversationScreen`. Renders a scrollable message list, an input bar, and handles real-time message delivery via SignalR, sending, and the initial scroll-to-first-unread behaviour.

## Key Classes / Functions

- **`ChatTab`** (`ConsumerStatefulWidget`) — Accepts `conversationId`, `title`, `senderAvatars`, `dmPhotoUrl`, `myPhotoUrl`, `initialUnreadCount`, and `lastReadMessageOrder`
- **`_ChatTabState`** — Owns scroll controller, message keys map, send state, SignalR subscription, initial-scroll flag, and emoji-picker open/closed flag
- **`_toggleEmojiPicker()`** — unfocuses the text field and shows the `EmojiPicker` panel, or the reverse; the field's `FocusNode` listener also auto-closes the picker if the field regains focus by any other path (tap, keyboard back), mirroring WhatsApp/Messenger's keyboard↔emoji-panel handoff
- **`_insertEmoji(Emoji)`** — splices the picked emoji into `_messageController`'s text at the current selection (falls back to text end if no selection) and moves the cursor past it
- **`_InputBar`** — Stateful send bar; leading emoji-toggle button (`emoji_emotions_outlined` ↔ `keyboard_alt_outlined` depending on picker state), animates opacity based on whether text is present; shows a spinner while `_sending`
- **`_MessageRow`** — Renders a single message bubble (mine vs theirs), avatar, and optional sender label
- **`_Bubble`** — Chat bubble with context-aware corner rounding (flat corner on last message in a run)
- **`_TimestampDivider`** — Date separator ("Today", "Yesterday", or `dd/mm/yyyy`)
- **`_SystemMessageRow`** — Centered italic text for system events (group creation, member addition)
- **`_Avatar`** — 28 px circle; shows a `photoUrl` network image or first-initial fallback

## State (`_ChatTabState`)

| Field | Purpose |
|-------|---------|
| `_messageController` | Text input controller |
| `_scrollController` | ListView scroll controller |
| `_messageKeys` | `Map<int, GlobalKey>` — keyed by `message.order`; used for `Scrollable.ensureVisible` on first unread |
| `_sending` | Disables send button during API call |
| `_didInitialScroll` | Guards the one-time initial scroll logic |
| `_showEmojiPicker` | Toggles the `EmojiPicker` panel below the input bar; mutually exclusive with keyboard focus |
| `_textFieldFocusNode` | Explicit `FocusNode` on the message field, needed to unfocus/refocus it when swapping to/from the emoji panel |
| `_signalRSub` | `StreamSubscription<ChatMessage>?` — listens to `SignalRService.onNewMessage` filtered by `conversationId` |

## Data Flow / Sequence

```
initState
  └─ signalRService.onNewMessage
       .where(m.conversationId == conversationId)
       .listen(m → messagesProvider(id).notifier.append(m))

build
  └─ ref.watch(messagesProvider(conversationId))
       ├─ loading → _LoadingState
       ├─ error   → _ErrorState (retry invalidates provider)
       └─ data    → ListView.builder
            └─ first build (initialUnreadCount > 0)?
                 Step A: jumpTo approxOffset  (force target item to render)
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

- [[chat_messages_provider]] — `messagesProvider(conversationId)`, `chatApiClientProvider`
- [[chat_api_client]] — `sendMessage`, `markAsRead`
- [[chat_message]] — `ChatMessage` value object
- [[../../../../core/providers/signal_r_provider]] — `signalRServiceProvider`
- [[social_data_provider]] — `conversationListProvider` (invalidated on send/read)
- [[auth_provider]] — `authStateProvider` for current user ID
- `emoji_picker_flutter` — `EmojiPicker`/`Emoji`/`Config` for the in-app emoji panel

## Notes

- Real-time delivery replaced the previous 5-second polling timer. `_signalRSub` is cancelled in `dispose()` to prevent memory leaks.
- Emoji panel and system keyboard are mutually exclusive, not stacked: opening one closes the other, matching standard chat-app UX (there is no dedicated `_textFieldFocusNode` before this — the field previously used an implicit, unmanaged focus node).
- Send button icon changed from `arrow_upward_rounded` to `arrow_forward_rounded`.
- Initial scroll uses two nested `addPostFrameCallback` calls: the first jump forces the target item to render; only then can `Scrollable.ensureVisible` locate its `GlobalKey`. Message keys are stored by `message.order` (not index) so they survive list reorders.
- The `silent: true` extra on `getMessages` and `markAsRead` suppresses the global SnackBar for background errors.

### Per-message avatar resolution

Each `_MessageRow`'s `photoUrl` is resolved as:

```
isMe ? widget.myPhotoUrl : (widget.senderAvatars[m.senderId] ?? widget.dmPhotoUrl)
```

- **Other members in a group** — looked up by `senderId` in `senderAvatars` (keyed by every group member's userId, built by [[conversation_screen]]).
- **The DM peer** — `senderAvatars` is empty for DMs, so it falls through to `dmPhotoUrl` (there's exactly one possible non-`isMe` sender in a DM, so no userId lookup is needed).
- **The caller's own messages** — always `myPhotoUrl` (from `myProfileProvider`), never looked up in `senderAvatars`/`dmPhotoUrl` even though a group's `senderAvatars` map technically also contains the caller's own entry.

Before this, `photoUrl` for `isMe` messages was hardcoded to `null` — every self-sent message showed a generic "me" initial regardless of the caller's real photo.
