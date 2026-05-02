---
title: conversation_screen.dart
type: file
dart_path: lib/features/chat/presentation/screens/conversation_screen.dart
---

# conversation_screen.dart

## Purpose

Root scaffold for an open conversation. Holds a two-tab layout (Chat + Map) and renders the shared AppBar with avatar, title, member count, and a settings button for groups.

## Key Classes

### `ConversationScreen` — `ConsumerStatefulWidget`

**Constructor params:**

| Param | Type | Description |
|-------|------|-------------|
| `conversationId` | `String` | The conversation's MongoDB ID |
| `item` | `Conversation?` | Pre-loaded metadata (title, isGroup, groupId, unreadCount, lastReadMessageOrder). May be null if navigated directly. |

**State (`_ConversationScreenState`):**
- Uses `SingleTickerProviderStateMixin` to own a `TabController` (2 tabs).
- Computes `_isGroup` and `_groupId` from `widget.item`.
- Watches `_groupProvider(groupId)` — a `FutureProvider.autoDispose.family<Group?, String>` defined in this file — to get live member count for the AppBar subtitle.

### Private Providers

| Provider | Type | Description |
|----------|------|-------------|
| `_groupProvider` | `FutureProvider.autoDispose.family<Group?, String>` | Fetches a single group via `socialApiClientProvider.getGroup(groupId)`. Returns null for empty groupId (DM). |

### Private Widgets

| Widget | Purpose |
|--------|---------|
| `_AppBarTitle` | Avatar (single vs group) + name + subtitle (DM or "N members") |
| `_StyledTabBar` | Custom pill-style tab bar — CHAT and MAP tabs with animated active state |
| `_TabPill` | Individual animated pill tab |
| `_StyledBackButton` | Rounded back button — navigates to `HomeRoutes.home` |
| `_StyledSettingsButton` | Tune icon — pushes `/group/{id}/manage` with title as extra |
| `_SingleAvatar` / `_GroupAvatar` | Avatar types for the AppBar |

## Navigation

- Back: `context.go(HomeRoutes.home)` (not `pop` — replaces the stack)
- Group settings: `context.push('/group/{conversationId}/manage', extra: title)`

## Tab Children

```
TabBarView
  [0] ChatTab(conversationId, title, initialUnreadCount, lastReadMessageOrder)
  [1] MapTab(conversationId, group, groupId)
```

`initialUnreadCount` and `lastReadMessageOrder` are forwarded from `widget.item` (defaulting to 0 if `item` is null). `MapTab` receives `group` from the `_groupProvider` result, falling back to `Group(id, name)` when still loading.

## Design Tokens

Local `_AppColors` and `_AppTypography` classes — not imported from theme. Colors: white surface `#FFFFFF`, background `#F8F8F8`, primary text `#111111`.

## Dependencies

- [[../../../home/data/social_data_provider]] — `socialApiClientProvider`
- [[../../../home/domain/models/conversation_item]] — `Conversation`
- [[../../../home/domain/models/group]] — `Group`
- [[../../../home/home_routes]] — `HomeRoutes`
- [[tabs/chat_tab]] — `ChatTab`
- [[tabs/map_tab]] — `MapTab`
