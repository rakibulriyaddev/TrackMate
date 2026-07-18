---
title: conversation_screen.dart
type: file
dart_path: lib/features/chat/presentation/screens/conversation_screen.dart
---

# conversation_screen.dart

## Purpose

Root scaffold for an open conversation. Holds a two-tab layout (Chat + Map) and renders the shared AppBar with avatar, title, member count, an inline CHAT/MAP toggle chip, and an info button for groups.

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
| `_AppBarTitle` | Avatar (single vs group) + name + subtitle (DM or "N members") — no longer carries the tab toggle |
| `_InlineTabToggle` | Compact chip toggle (chat-bubble / map icons, 32px circles) in the AppBar `actions`, replacing the old full-width tab row |
| `_ToggleIcon` | Single animated circle within `_InlineTabToggle` — filled black when active |
| `_StyledBackButton` | Rounded back button — navigates to `HomeRoutes.home` |
| `_StyledSettingsButton` | Info-circle icon (`Icons.info_outline_rounded`, 24px, no border/box) — pushes `/group/{id}/manage` with title as extra |
| `_SingleAvatar` / `_GroupAvatar` | Avatar types for the AppBar. `_SingleAvatar` renders `photoUrl` via `Image.network` with a person-icon fallback; `_GroupAvatar` is still a static group icon (no per-member photo/collage). |

## Navigation

- Back: `context.go(HomeRoutes.home)` (not `pop` — replaces the stack)
- Group settings: `context.push('/group/{conversationId}/manage', extra: title)`

## AppBar Layout (updated)

`_InlineTabToggle` sits in `AppBar.actions`, not inside the title `Row` — this lets it hug the right edge next to the info button instead of trailing immediately after the title text. `AppBar.bottom` (the old `_StyledTabBar` row) was removed entirely; tab switching now only happens through the two 32px circles in the toggle, each calling `_tabController.animateTo(index)`.

## Tab Children

```
TabBarView
  [0] ChatTab(conversationId, title, senderAvatars, dmPhotoUrl, myPhotoUrl,
              initialUnreadCount, lastReadMessageOrder)
  [1] MapTab(conversationId, group, groupId, isGroup)
```

`initialUnreadCount` and `lastReadMessageOrder` are forwarded from `widget.item` (defaulting to 0 if `item` is null). `MapTab` receives `group` from the `_groupProvider` result, falling back to `Group(id, name)` when still loading, plus `isGroup: _isGroup` so it knows whether to poll `getGroup` or `getDmLocation` (see [[../../../chat/presentation/screens/tabs/map_tab\|map_tab]]).

### Avatar/photo wiring

- `_AppBarTitle.photoUrl` — `_isGroup ? null : widget.item?.photoUrl` (the DM peer's photo; groups still show the static `_GroupAvatar`).
- `ChatTab.senderAvatars` — `{ for m in group?.members ?? [] : m.userId: m.photoUrl }`, i.e. a group's per-sender photo map built fresh each build from the already-fetched `_groupProvider` result. Empty for DMs (no `GroupModel`).
- `ChatTab.dmPhotoUrl` — `_isGroup ? null : widget.item?.photoUrl`. Fallback used by `ChatTab`/`_MessageRow` whenever `senderAvatars` has no entry for a sender — covers the DM peer, whose raw userId isn't otherwise known here.
- `ChatTab.myPhotoUrl` — `ref.watch(myProfileProvider).valueOrNull?.photoUrl`. Used for the caller's own message bubbles in both DMs and groups (previously hardcoded to `null`, always showing an "M"/generic initial regardless of the real photo).

## Design Tokens

Local `_AppColors` and `_AppTypography` classes — not imported from theme. Colors: white surface `#FFFFFF`, background `#F8F8F8`, primary text `#111111`.

## Dependencies

- [[../../../home/data/social_data_provider]] — `socialApiClientProvider`, `myProfileProvider`
- [[../../../home/domain/models/conversation_item]] — `Conversation`
- [[../../../home/domain/models/group]] — `Group`
- [[../../../home/home_routes]] — `HomeRoutes`
- [[tabs/chat_tab]] — `ChatTab`
- [[tabs/map_tab]] — `MapTab`
