---
title: chat_tab.dart
type: file
dart_path: lib/features/chat/presentation/screens/tabs/chat_tab.dart
---

# chat_tab.dart

## Purpose

The chat panel inside `ConversationScreen`. Renders a scrollable message list, an input bar, and handles real-time message delivery via SignalR, sending (with optional swipe-to-reply), the initial scroll-to-first-unread behaviour, and sent/delivered/seen status ticks on the caller's own messages.

## Key Classes / Functions

- **`ChatTab`** (`ConsumerStatefulWidget`) — Accepts `conversationId`, `title`, `senderAvatars`, `dmPhotoUrl`, `myPhotoUrl`, `initialUnreadCount`, `lastReadMessageOrder`, `peerLastReadMessageOrder`, and `isGroup`
- **`_ChatTabState`** — Owns scroll controller, message keys map, send state, three SignalR subscriptions, initial-scroll flag, emoji-picker open/closed flag, the reply-target state, and the message-status-tick state (see below)
- **`_MsgStatus`** (enum: `sent`/`delivered`/`seen`) + **`_statusFor(message, peerLastReadMessageOrder, deliveredMessageIds)`** — pure top-level function deriving a message's tick state; see **Message Status Ticks** below
- **`_toggleEmojiPicker()`** — unfocuses the text field and shows the `EmojiPicker` panel, or the reverse; the field's `FocusNode` listener also auto-closes the picker if the field regains focus by any other path (tap, keyboard back), mirroring WhatsApp/Messenger's keyboard↔emoji-panel handoff
- **`_insertEmoji(Emoji)`** — splices the picked emoji into `_messageController`'s text at the current selection (falls back to text end if no selection) and moves the cursor past it
- **`_toggleTicks(messageId)`** — toggles `_revealedMessageId`; see **Message Status Ticks**
- **`_setReplyTarget(message)` / `_cancelReply()`** — set/clear `_replyTarget`; see **Swipe-to-Reply** below
- **`_InputBar`** — Stateful send bar; leading emoji-toggle button (`emoji_emotions_outlined` ↔ `keyboard_alt_outlined` depending on picker state), animates opacity based on whether text is present; shows a spinner while `_sending`
- **`_MessageRow`** — Renders a single message bubble (mine vs theirs), avatar, optional sender label, and (mine only) a tap gesture + optional tick row
- **`_Bubble`** — Chat bubble with context-aware corner rounding (flat corner on last message in a run); optionally renders a quoted-message snippet above the text when `replyPreviewText` is set
- **`_SwipeToReplyRow`** — Wraps each `_MessageRow` (both mine and theirs); see **Swipe-to-Reply** below
- **`_ReplyPreviewBar`** — Banner shown above `_InputBar` while `_replyTarget != null`; shows the quoted sender/text with a cancel (×) button
- **`_StatusTicks`** — `Icon(check | done_all)`, gray or accent-blue depending on `_MsgStatus`; see **Message Status Ticks**
- **`_TimestampDivider`** — Date separator ("Today", "Yesterday", or `dd/mm/yyyy`)
- **`_SystemMessageRow`** — Centered italic text for system events (group creation, member addition)
- **`_Avatar`** — 28 px circle; shows a `photoUrl` network image or first-initial fallback

## Swipe-to-Reply

Messenger-style: dragging a message bubble rightward reveals a reply icon and, past a threshold, arms a reply — mirrors the tap-to-reveal-ticks gesture already on `isMe` bubbles rather than replacing it.

- **`_SwipeToReplyRow`** (`StatefulWidget` + `SingleTickerProviderStateMixin`) wraps the whole `_MessageRow` in the `ListView.builder` item (both `isMe` and theirs branches — swipe works on any message, unlike the tick-tap gesture which is `isMe`-only). It owns an `AnimationController` (0.0–1.0) driving `_offsetPx = controller.value * _maxDragPx` (`_maxDragPx = 64`, `_triggerDragPx = 48`).
  - `onHorizontalDragUpdate` sets `_controller.value` directly from the cumulative drag delta (clamped to `[0, _maxDragPx]`) — instantaneous, no animation during the drag itself.
  - Crossing `_triggerDragPx` for the first time in a given drag fires `HapticFeedback.selectionClick()` once (`_triggeredThisDrag` flag, reset in `onHorizontalDragStart`).
  - `onHorizontalDragEnd` calls `widget.onReply()` only if the drag crossed the trigger threshold, then always `_controller.animateTo(0, curve: Curves.easeOut)` to snap the bubble back — the message is never removed from the list (deliberately not a `Dismissible`).
  - Visually: a `Stack` with a left-aligned reply icon (`Icons.reply_rounded`, opacity ramping in as `_offsetPx` approaches `_triggerDragPx`) behind a `Transform.translate(offset: Offset(_offsetPx, 0))`-wrapped row.
  - Only rightward drag has any effect — leftward deltas are clamped to 0, there's no swipe-to-reply in the other direction.
  - Coexists with the `isMe`-only tap-to-reveal-ticks `GestureDetector` inside `_MessageRow`/`_Bubble`: horizontal drag and tap are different gesture recognizers, resolved independently by Flutter's gesture arena, and the reversed `ListView`'s own vertical scroll gesture is on a different axis so doesn't compete either.
- **`onReply` callback** → `_ChatTabState._setReplyTarget(message)` — stores the swiped `ChatMessage` in `_replyTarget` and refocuses the text field (`_textFieldFocusNode.requestFocus()`), so the keyboard comes up ready to type the reply immediately.
- **`_ReplyPreviewBar`** renders above `_InputBar` whenever `_replyTarget != null`: sender name (`'You'` if `_replyTarget!.senderId == currentUserId`, else `senderName`), a one-line ellipsized snippet of `_replyTarget!.text`, and a cancel button wired to `_cancelReply()`.
- **`_sendMessage()`** reads `_replyTarget?.id` before clearing state, passes it as `replyToMessageId` to `ChatApiClient.sendMessage(...)`, and clears `_replyTarget` in the same `setState` that flips `_sending = true` — so the preview bar disappears the instant send is tapped, not after the request round-trips.
- **Rendering a reply on the receiving/history side**: `ListView.builder`'s `itemBuilder` passes `replyPreviewText: m.replyToMessageContent` into `_MessageRow` → `_Bubble`, which renders it as a small bordered snippet block above the message text when non-null/non-empty. This is the server-denormalised snapshot (see [[../backend/ChatController|ChatController.md]]/[[../backend/MessageDto|MessageDto.md]]) — no separate lookup of the original message by id, no distinction if the original was later edited/deleted.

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
| `_messagesReadSub` | `StreamSubscription<MessagesReadEvent>?` — DMs only (`!widget.isGroup`); updates `_peerLastReadMessageOrder` |
| `_messageDeliveredSub` | `StreamSubscription<MessageDeliveredEvent>?` — DMs only; adds to `_deliveredMessageIds` |
| `_peerLastReadMessageOrder` | `int?` — seeded from `widget.peerLastReadMessageOrder` in `initState`, then kept live by `_messagesReadSub`. Always stays `null` for groups (subscription never wired). |
| `_deliveredMessageIds` | `Set<String>` — ephemeral, session-only message ids acked as delivered. Never populated for groups. |
| `_revealedMessageId` | `String?` — the one message whose tick is currently tapped into view; `null` = show the default tick only |
| `_replyTarget` | `ChatMessage?` — the message swiped-on, pending send as a reply; `null` = no reply in progress, no preview bar shown |

## Message Status Ticks

Sent/delivered/seen indicator on the caller's own outgoing messages — DMs only; groups always show a plain sent tick (single check, never delivered/seen). Nothing is persisted per-message — status is derived client-side each build from two ephemeral/live-only inputs plus a hard `isGroup` gate:

```
_statusFor(message, peerLastReadMessageOrder, deliveredMessageIds):
    peerLastReadMessageOrder != null && message.order <= peerLastReadMessageOrder → seen
    deliveredMessageIds.contains(message.id)                                     → delivered
    else                                                                          → sent
```

- **`seen`** — `_peerLastReadMessageOrder` starts from `widget.peerLastReadMessageOrder` (from `UserConversationDto.PeerLastReadMessageOrder`, see [[../../../home/domain/models/conversation_item|conversation_item.dart]]/[[../../../../04_Home/backend/UserConversationDto|UserConversationDto]]) and is updated live by `_messagesReadSub` whenever the peer's own `MarkAsRead` broadcasts `MessagesRead` (see [[../../../../05_Conversation/backend/ChatController|ChatController]]) — filtered to ignore the event when `e.userId == myUserId` (my own `MarkAsRead` also broadcasts, but doesn't move my own ticks).
- **`delivered`** — populated only by a live `MessageDelivered` ack (see [[../../../../05_Conversation/backend/ChatHub|ChatHub]]'s `AckDelivered`, triggered from [[../../../home/presentation/screens/home_screen|home_screen.dart]]'s global `onNewMessage` listener). Purely in-memory — if the app restarts before a per-message ack round-trips, that message's tick just falls back to `sent` until the peer's next `MarkAsRead` (which implies delivered too, since `seen` is checked first).
- **Groups stay sent-only** — `_messagesReadSub`/`_messageDeliveredSub` are never subscribed when `widget.isGroup` is true, so `_peerLastReadMessageOrder` stays `null` and `_deliveredMessageIds` stays empty forever; `_statusFor` then always falls through to `sent`. This is deliberate: one member's `MarkAsRead` isn't "everyone in the group saw it," and there's no per-member read state to check against.

**Visibility rule** — at most one message's ticks are ever visible:
```
showTicks(message) = isMe && (
    message.id == _revealedMessageId
    || (_revealedMessageId == null && message is the chronologically-last message)
)
```
So by default only the very last message shows a tick, and only if it's mine (if the peer's message is the most recent one, no default tick shows anywhere). Tapping any of my own bubbles calls `_toggleTicks(m.id)`, which sets `_revealedMessageId` to that id — or back to `null` if it was already the revealed one. Because it's a single nullable field, tapping a different message automatically hides whichever tick was showing before; there's no way for two ticks to be visible at once.

Rendered by `_StatusTicks`: `Icons.check` for `sent`, `Icons.done_all` for `delivered`/`seen`, colored `_C.textTertiary` (gray) unless `seen`, which uses the new `_C.seenTick` (`#3897F0`) accent blue.

## Data Flow / Sequence

```
initState
  ├─ signalRService.onNewMessage
  │      .where(m.conversationId == conversationId)
  │      .listen(m → messagesProvider(id).notifier.append(m))
  └─ if (!isGroup):
       ├─ signalRService.onMessagesRead.where(conversationId match)
       │      .listen(e → if e.userId != myUserId: setState(_peerLastReadMessageOrder = e.lastReadMessageOrder))
       └─ signalRService.onMessageDelivered.where(conversationId match)
              .listen(e → setState(_deliveredMessageIds.add(e.messageId)))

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
  → ChatApiClient.sendMessage(conversationId, text, replyToMessageId: _replyTarget?.id)
  → clears _replyTarget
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
- [[../../../../core/services/signal_r_service]] — `MessagesReadEvent`, `MessageDeliveredEvent` types, `onMessagesRead`/`onMessageDelivered` streams
- [[social_data_provider]] — `conversationListProvider` (invalidated on send/read)
- [[auth_provider]] — `authStateProvider` for current user ID (also used to ignore my own `MessagesRead` broadcasts)
- `emoji_picker_flutter` — `EmojiPicker`/`Emoji`/`Config` for the in-app emoji panel

## Notes

- Real-time delivery replaced the previous 5-second polling timer. `_signalRSub`, `_messagesReadSub`, and `_messageDeliveredSub` are all cancelled in `dispose()` to prevent memory leaks.
- Tapping a message bubble (mine only) is a `GestureDetector` wrapped around `_Bubble` inside `_MessageRow`'s `isMe` branch (`onTapBubble`, `HitTestBehavior.opaque`) — theirs-branch bubbles have no tap handler, tapping a peer's message does nothing. Swiping (either branch) is handled separately by `_SwipeToReplyRow`, see **Swipe-to-Reply** above.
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
