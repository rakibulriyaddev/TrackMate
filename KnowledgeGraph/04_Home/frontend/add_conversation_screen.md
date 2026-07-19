---
title: add_conversation_screen.dart
type: file
dart_path: lib/features/home/presentation/screens/add_conversation_screen.dart
---

# add_conversation_screen.dart

## Purpose

Screen for starting a new direct message, with two independent discovery paths: type a username to search, or (if the device's location is on) tap a "N people near you" banner to browse the 10 closest users and start a DM without knowing their username. Tapping any result — search or nearby — calls `startDm` and navigates directly into the new conversation.

## Key Class

**`AddConversationScreen`** — `ConsumerStatefulWidget`, no constructor params.

## State (`_AddConversationScreenState`)

| Field | Type | Purpose |
|-------|------|---------|
| `_controller` | `TextEditingController` | Search input |
| `_results` | `List<Friend>` | Current search results |
| `_loading` | `bool` | Shows spinner while search is in flight |
| `_error` | `String?` | Set to `'Search failed'` on exception |
| `_startingDmFor` | `String?` | UserId of the row currently opening a DM — shows a per-row spinner (shared by both search results and nearby-sheet rows) |
| `_debounce` | `Timer?` | Debounces search input (350ms) |
| `_nearby` | `List<NearbyUser>` | Current nearby-users list |
| `_nearbyLoading` | `bool` | Guards against overlapping `_loadNearby` calls (not surfaced in UI — nearby is a secondary feature, no visible loading state) |
| `_nearbyTimer` | `Timer?` | Re-fetches nearby list every 30s while location is on |

## Key Methods

### `_onQueryChanged(String q)`
`TextField.onChanged` handler:
1. Cancels any pending `_debounce` timer.
2. If `q` is empty: clears results/error/loading immediately, no API call.
3. Otherwise: starts a new 350ms `Timer` that calls `_search(q)` — so fast typing only fires one request per pause, not one per keystroke.

### `_search(String q)`
1. Sets `_loading = true`, calls `client.searchUsers(q.trim())`.
2. On success: populates `_results`.
3. On error: sets `_error = 'Search failed'`.

### `_onLocationChanged()` / `_loadNearby()`
Listens to [[../../../_Shared/frontend/location_status_service|locationAvailableNotifier]] (`addListener` in `initState`, `removeListener` in `dispose`):
- **Location on:** calls `_loadNearby()` immediately, then starts `_nearbyTimer` (30s periodic, `??=` so re-triggers don't stack a second timer) — same cadence as the DM/map distance polling in [[../../05_Conversation/frontend/conversation_screen|conversation_screen.dart]] and [[../../06_Map/frontend/map_tab|map_tab.dart]], for a consistent freshness model across all "how far away" features.
- **Location off:** cancels `_nearbyTimer`, clears `_nearby` if non-empty.

`_loadNearby()` calls `client.getNearbyUsers()`; fails silently on error (secondary feature — search still works regardless).

### `_startDm(String userId)`
Generalized from a `Friend`-typed param to a plain `userId` string so both search results (`Friend`) and nearby results (`NearbyUser`) can share one call site:
1. Sets `_startingDmFor = userId` (per-row spinner, disables tap).
2. Calls `client.startDm(userId)`.
3. Invalidates `conversationListProvider` to refresh the home list.
4. `context.pushReplacement(conversationPath, extra: conversation)` — replaces rather than pushes so back-navigation returns to home.
5. On error: shows a floating `SnackBar`.

### `_openNearbySheet()`
`showModalBottomSheet` listing all fetched `_nearby` users — handle, "{n} people near you" header, `ListView` of `_PersonRow`s each with a distance pill trailing widget. Tapping a row pops the sheet then calls `_startDm(user.id)`.

## UI States

### Search results (`_buildBody()`)

| Condition | Displays |
|-----------|---------|
| `_loading == true` | Centered `CircularProgressIndicator` |
| `_error != null` | Error text message |
| `_results.isEmpty && input is empty` | "Type a username to search" |
| `_results.isEmpty && input is non-empty` | "No users found" |
| `_results.isNotEmpty` | `ListView` of `_PersonRow`s (chevron trailing, no distance pill) |

### Nearby (between the search box and `_buildBody()`, via `ValueListenableBuilder<bool>` on `locationAvailableNotifier`)

| Condition | Displays |
|-----------|---------|
| Location off | Dashed-border prompt card: icon, "Turn on location to see who's nearby", "Enable" button → `attemptEnableLocation()` |
| Location on, `_nearby` empty | Nothing (`SizedBox.shrink()` — no empty-state banner for a secondary feature; loading and "no one nearby" look identical) |
| Location on, `_nearby` non-empty | Tappable banner: accent dot + "`_nearbyCountLabel`" + "Closest: {name} · {distance}" subtitle + chevron → opens the bottom sheet |

`_nearbyCountLabel` handles pluralization: `"1 person near you"` vs `"{n} people near you"`.

## Shared Widgets (this file)

| Widget | Purpose |
|--------|---------|
| `_PersonRow` | Row used by **both** search results and the nearby sheet — avatar (photo/initials), title, optional subtitle, optional `trailing` widget (distance pill for nearby, nothing/chevron for search), busy spinner when `isBusy` |
| `_DistancePill` | Small rounded accent-colored badge showing a distance string (e.g. `"1.1 km"`) — used as `_PersonRow.trailing` for nearby rows only |
| `_SearchResultAvatarInitial` | Initials fallback used by `_PersonRow`'s avatar |

## Dependencies

- [[../../../_Shared/frontend/location_status_service]] — `locationAvailableNotifier`, `attemptEnableLocation()`
- [[../../data/social_data_provider]] — `socialApiClientProvider`, `conversationListProvider`
- [[../../domain/models/friend]] — `Friend`
- [[../../domain/models/nearby_user]] — `NearbyUser`
- [[../../home_routes]] — `HomeRoutes.conversationPath`
