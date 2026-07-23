---
title: conversation_screen.dart
type: file
dart_path: lib/features/chat/presentation/screens/conversation_screen.dart
---

# conversation_screen.dart

## Purpose

Root scaffold for an open conversation. Holds a two-tab layout (Chat + Map) and renders the shared AppBar with avatar, title, subtitle (member count for groups, live distance for DMs), an inline CHAT/MAP toggle chip, and an info button for groups. For DMs, this screen also owns the single `GetDmLocation` poll and pushes the result down into [[../../06_Map/frontend/map_tab|map_tab.dart]] — see **DM Location Polling** below.

## Key Classes

### `ConversationScreen` — `ConsumerStatefulWidget`

**Constructor params:**

| Param | Type | Description |
|-------|------|-------------|
| `conversationId` | `String` | The conversation's MongoDB ID |
| `item` | `Conversation?` | Pre-loaded metadata (title, isGroup, groupId, unreadCount, lastReadMessageOrder). May be null if navigated directly. |

**State (`_ConversationScreenState`):**
- Uses `SingleTickerProviderStateMixin` to own a `TabController` (2 tabs).
- Computes `_isGroup`, `_groupId`, and `_title` (getter, `widget.item?.title ?? 'Conversation'`) from `widget.item`.
- Watches `_groupProvider(groupId)` — a `FutureProvider.autoDispose.family<Group?, String>` defined in this file — to get live member count for the AppBar subtitle (groups only).
- For DMs (`!_isGroup`), owns `_dmDistanceLabel`, `_dmGroup`, and `_dmLocationTimer` — see **DM Location Polling**.
- `initState` sets `ActiveConversationTracker.current = widget.conversationId`; `dispose` clears it back to `null` (only if it still equals this screen's own id, guarding against a stale clear if a second conversation mounted before this one unmounted). This lets [[../../../core/services/push_notification_service|push_notification_service]] suppress a redundant local-notification banner for a push that arrives for whichever conversation the user already has open — see [[../../../core/services/active_conversation_tracker|active_conversation_tracker]].

## DM Location Polling

For a 1:1 conversation, this screen is the *only* place that calls `GetDmLocation` — both the AppBar's distance subtitle and `MapTab`'s member/marker data come from this single poll, avoiding the double-fetch that existed when `MapTab` also polled the same endpoint independently (both tabs stay mounted simultaneously inside `TabBarView`, so two independent 30s timers meant two requests per tick for identical data).

| Field | Type | Purpose |
|-------|------|---------|
| `_dmDistanceLabel` | `String?` | e.g. `"1.1 km away (now)"` / `"1.1 km away (5 min ago)"` — null while unknown or if the peer hasn't shared location; falls back to the literal `"DM"` in the AppBar when null |
| `_dmGroup` | `Group?` | The 2-member `[me, peer]` list, wrapped as a `Group` so it can be handed to `MapTab` unchanged; null until the first fetch resolves |
| `_dmPeer` | `GroupMember?` | The peer's `GroupMember` (found alongside `me` in the same split) — kept separately so `_dmPeer?.isActive` can drive the AppBar avatar's presence dot without pulling it back out of `_dmGroup` |
| `_dmLocationTimer` | `Timer?` | 30s periodic — same cadence as [[../../06_Map/frontend/map_tab|map_tab]]'s own group polling and [[../../04_Home/frontend/add_conversation_screen|add_conversation_screen]]'s nearby-users refresh |

**`_fetchDmLocation()`** (called once in `initState` for DMs, then every 30s):
1. `client.getDmLocation(conversationId)` → `List<GroupMember>`.
2. Splits into `me`/`peer` by comparing `m.userId` against `authStateProvider`'s current user (not by list order/index — safer against the backend's array-order assumption).
3. If both have a location: `_dmDistanceLabel = GeoUtils.formatDistanceStatus(haversineMeters(me, peer), isActive: peer.isActive, updatedAt: peer.location!.updatedAt)` — appends `"(now)"` if the peer is active (location <1 min old), else `"({formatRelativeAgo})"` e.g. `"(5 min ago)"` (see [[../../../_Shared/frontend/geo_utils|geo_utils.dart]]).
4. Always rebuilds `_dmGroup = Group(id: conversationId, name: _title, members: members)` and sets `_dmPeer = peer` on success — `_dmGroup` is a **stable field**, not reconstructed inline in `build()`, so its object identity only changes when a real new fetch completes. This matters because `MapTab.didUpdateWidget` compares `old.group != widget.group` by reference to decide whether to re-sync and re-run in-app-navigation route refresh; a fresh `Group(...)` on every unrelated `ConversationScreen` rebuild would have caused spurious OSRM route refetches.
5. Fails silently on error — keeps the last known label/group/peer (secondary UI detail).

## AppBar Presence Dot

`_AppBarTitle.dmIsActive` (`_isGroup ? null : _dmPeer?.isActive`) is passed through to `_SingleAvatar.isActive` (`bool?`) — `null` hides the dot entirely (unknown yet, or a group), `true`/`false` renders a green/gray dot bottom-right of the avatar. Same "pulled within the last minute" rule as everywhere else (`GroupMember.isActive`, `Conversation.isActive`) — sourced here from the DM poll rather than the conversation-list's `peerLastLocationAt`, since this screen already has fresher per-tick data.

### Private Providers

| Provider | Type | Description |
|----------|------|-------------|
| `_groupProvider` | `FutureProvider.autoDispose.family<Group?, String>` | Fetches a single group via `socialApiClientProvider.getGroup(groupId)`. Returns null for empty groupId (DM). |

### Private Widgets

| Widget | Purpose |
|--------|---------|
| `_AppBarTitle` | Avatar (single vs group) + name + subtitle — "N members" for groups, `dmDistanceLabel ?? 'DM'` for 1:1s (see **DM Location Polling**) — no longer carries the tab toggle |
| `_InlineTabToggle` | Compact chip toggle (chat-bubble / map icons, 32px circles) in the AppBar `actions`, replacing the old full-width tab row |
| `_ToggleIcon` | Single animated circle within `_InlineTabToggle` — filled black when active |
| `_StyledBackButton` | Rounded back button — navigates to `HomeRoutes.home` |
| `_StyledSettingsButton` | Info-circle icon (`Icons.info_outline_rounded`, 24px, no border/box) — pushes `/group/{id}/manage` with title as extra |
| `_SingleAvatar` / `_GroupAvatar` | Avatar types for the AppBar. `_SingleAvatar` renders `photoUrl` via `Image.network` with a person-icon fallback, plus an optional green/gray presence dot (`isActive`, see **AppBar Presence Dot** below); `_GroupAvatar` is still a static group icon (no per-member photo/collage, no presence dot). |

## Navigation

- Back: `context.go(HomeRoutes.home)` (not `pop` — replaces the stack)
- Group settings: `context.push('/group/{conversationId}/manage', extra: title)`

## AppBar Layout (updated)

`_InlineTabToggle` sits in `AppBar.actions`, not inside the title `Row` — this lets it hug the right edge next to the info button instead of trailing immediately after the title text. `AppBar.bottom` (the old `_StyledTabBar` row) was removed entirely; tab switching now only happens through the two 32px circles in the toggle, each calling `_tabController.animateTo(index)`.

## Swipe Disabled

`TabBarView.physics` is `NeverScrollableScrollPhysics` (was `ClampingScrollPhysics`) — horizontal swipe no longer switches between Chat and Map. `_InlineTabToggle` (`_tabController.animateTo(index)`) is the only way to switch tabs now. This also frees up the left-edge swipe gesture for Android's native back navigation, which previously conflicted with the tab-swipe gesture. Same fix applied to [[../../04_Home/frontend/home_screen|home_screen.dart]]'s All/Unread `TabBarView`.

## Tab Children

```
TabBarView
  [0] ChatTab(conversationId, title, senderAvatars, dmPhotoUrl, myPhotoUrl,
              initialUnreadCount, lastReadMessageOrder,
              peerLastReadMessageOrder, isGroup)
  [1] MapTab(conversationId, group, groupId, isGroup)
```

`initialUnreadCount` and `lastReadMessageOrder` are forwarded from `widget.item` (defaulting to 0 if `item` is null). `peerLastReadMessageOrder` is forwarded as-is (`widget.item?.peerLastReadMessageOrder`, stays `null` for groups/missing `item`) and `isGroup: _isGroup` — both feed `ChatTab`'s message-status-tick logic (see [[tabs/chat_tab|chat_tab.dart]]): `isGroup` gates the whole feature off for group conversations (sent-only ticks), `peerLastReadMessageOrder` seeds the initial "seen" watermark for DMs. `MapTab.group` is `_isGroup ? (group from _groupProvider) : _dmGroup` (both falling back to an empty `Group(id, name)` placeholder while loading), plus `isGroup: _isGroup` — `MapTab` only self-polls for groups now; for DMs it's entirely fed by this screen's `_dmGroup` (see **DM Location Polling** above and [[../../../chat/presentation/screens/tabs/map_tab|map_tab]]).

### Avatar/photo wiring

- `_AppBarTitle.photoUrl` — `_isGroup ? null : widget.item?.photoUrl` (the DM peer's photo; groups still show the static `_GroupAvatar`).
- `ChatTab.senderAvatars` — `{ for m in group?.members ?? [] : m.userId: m.photoUrl }`, i.e. a group's per-sender photo map built fresh each build from the already-fetched `_groupProvider` result. Empty for DMs (no `GroupModel`).
- `ChatTab.dmPhotoUrl` — `_isGroup ? null : widget.item?.photoUrl`. Fallback used by `ChatTab`/`_MessageRow` whenever `senderAvatars` has no entry for a sender — covers the DM peer, whose raw userId isn't otherwise known here.
- `ChatTab.myPhotoUrl` — `ref.watch(myProfileProvider).valueOrNull?.photoUrl`. Used for the caller's own message bubbles in both DMs and groups (previously hardcoded to `null`, always showing an "M"/generic initial regardless of the real photo).

## Design Tokens

Local `_AppColors` and `_AppTypography` classes — not imported from theme. Colors: white surface `#FFFFFF`, background `#F8F8F8`, primary text `#111111`.

## Dependencies

- [[auth_provider]] — `authStateProvider` (identifies `me` vs `peer` in `_fetchDmLocation`)
- [[../../_Shared/frontend/geo_utils]] — `GeoUtils.haversineMeters`/`formatDistanceStatus` for `_dmDistanceLabel`
- [[../../../home/data/social_data_provider]] — `socialApiClientProvider`, `myProfileProvider`
- [[../../../home/domain/models/conversation_item]] — `Conversation`
- [[../../../home/domain/models/group]] — `Group`, `GroupMember`
- [[../../../home/home_routes]] — `HomeRoutes`
- [[tabs/chat_tab]] — `ChatTab`
- [[tabs/map_tab]] — `MapTab`
- [[../../../core/services/active_conversation_tracker|active_conversation_tracker]] — `ActiveConversationTracker.current`, set/cleared on mount/dispose
