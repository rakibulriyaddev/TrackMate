---
title: active_conversation_tracker.dart
type: file
dart_path: lib/core/services/active_conversation_tracker.dart
---

# active_conversation_tracker.dart

## Purpose

Tiny app-wide tracker of which conversation (if any) is currently open on screen, so [[push_notification_service|PushNotificationService]] can suppress a redundant local-notification banner for a push that arrives for the conversation the user is already looking at — the live SignalR message-append flow in that screen already surfaces the new message.

## Key Class

- **`ActiveConversationTracker`** — non-instantiable (private constructor), exposes a single static field:
  - `static String? current` — the conversationId currently on-screen, or `null` if none.

## Data Flow

```
ConversationScreen.initState  → ActiveConversationTracker.current = conversationId
ConversationScreen.dispose    → ActiveConversationTracker.current = null
                                    (only if it still equals this screen's own id)

PushNotificationService._handleForegroundMessage(message)
    if message.conversationId == ActiveConversationTracker.current → no-op
    else                                                           → show banner
```

## Dependencies

- [[../../05_Conversation/frontend/conversation_screen|conversation_screen.dart]] — sets/clears `current` on mount/dispose
- [[push_notification_service|push_notification_service.dart]] — reads `current` to decide whether to show a foreground banner

## Notes

Deliberately a bare static field, not a Riverpod provider or `ValueNotifier` — nothing needs to *react* to changes in it, it's only ever read at the moment a push arrives. The dispose-time clear is guarded (`if (ActiveConversationTracker.current == widget.conversationId)`) so that if a second `ConversationScreen` has already mounted and set a new `current` before the first one's dispose runs, the first screen's teardown doesn't stomp the second screen's still-active id.
