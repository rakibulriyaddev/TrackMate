---
title: map_tab.dart
type: file
dart_path: lib/features/chat/presentation/screens/tabs/map_tab.dart
---

# map_tab.dart

## Purpose

The Map tab inside `ConversationScreen`. Renders a live OpenStreetMap with member location pins and a bottom sheet listing all group members. Works for **both groups and DMs** — DMs poll a dedicated 2-person location endpoint since there's no `GroupModel` backing a 1:1 conversation.

This is the **one place in the app where location is genuinely mandatory** — viewing others' live location requires your own location to be on. Everywhere else (home, splash) location is a non-blocking reminder at most; see [[../../02_LocationPermission/_index|02_LocationPermission]].

## Key Class

**`MapTab`** — `ConsumerStatefulWidget`

| Param | Type | Description |
|-------|------|-------------|
| `conversationId` | `String` | The conversation ID — used to poll `getDmLocation` for DMs |
| `group` | `Group` | Initial group data (passed from `ConversationScreen`). For DMs this is an inert empty placeholder (`Group(id: conversationId, name: title)`) — see the `didUpdateWidget` note below. |
| `groupId` | `String` | The actual MongoDB group ID. Empty for DMs. |
| `isGroup` | `bool` | Whether this conversation is a group vs. a 1:1 DM. Controls which endpoint `_pollLocations` calls. |

## State (`_MapTabState`)

| Field | Purpose |
|-------|---------|
| `_mapController` | `MapController` — programmatic map centering |
| `_selected` | `GroupMember?` — currently tapped member |
| `_liveGroup` | `Group` — refreshed by polling; starts as `widget.group` |
| `_pollTimer` | `Timer?` — calls `_pollLocations()` every 30 s |
| `_pulseController` | `AnimationController` — drives me-pin pulse (1.6 s repeat) |
| `_pulseAnimation` | `Tween(0.82 → 1.18)` — scale animation for me-marker |
| `_routeDio` | `Dio` — dedicated client for OSRM route requests |
| `_navTarget` | `GroupMember?` — member currently being navigated to, or `null` |
| `_routePoints` | `List<LatLng>` — decoded route geometry, drawn as a `Polyline` |
| `_routeDistanceM` / `_routeDurationS` | `double?` — route distance/duration from OSRM, shown in the nav banner |
| `_routeLoading` | `bool` — true while the first route fetch for a `_startNavigation` call is in flight |

## Lifecycle

- `initState` — starts `_pollTimer` (groups: only if `groupId` non-empty; DMs: always); initialises pulse animation. For DMs, also fires an immediate `_pollLocations()` call so the map doesn't sit empty for up to 30s waiting for the first tick (groups don't need this since `widget.group` already arrives pre-fetched from `ConversationScreen`'s `_groupProvider`).
- `didUpdateWidget` — accepts fresh `Group` data pushed from `ConversationScreen`, but **only when `widget.isGroup` is true**. **Bug fixed:** this used to run unconditionally (`if (old.group != widget.group)`), and for DMs `ConversationScreen` constructs a brand-new empty placeholder `Group` object on *every* rebuild (object identity always differs since it's a plain `group ?? Group(...)` inline construction, and `ConversationScreen`'s own `TabController` listener calls `setState` on every tab-switch animation tick) — so opening the Map tab on a DM would trigger a rebuild that stomped the just-fetched `_liveGroup` back to the empty placeholder, permanently showing "0/0 on map" / "No locations shared yet" even though `_pollLocations` had successfully fetched real data moments earlier. Gating the sync on `isGroup` fixes it: DMs manage `_liveGroup` entirely through their own polling.
- `dispose` — cancels `_pollTimer`, disposes `_pulseController`, closes `_routeDio`.
- `build()` — wraps everything in `ValueListenableBuilder<bool>(valueListenable: locationAvailableNotifier, ...)`: when `false`, renders `_LocationRequiredGate` **instead of** the map entirely; when `true`, renders the `child` (the actual map content, extracted into `_buildMapContent(BuildContext)` so it can be passed as the builder's `child` and not rebuild on every notifier tick).

## Polling

| Timer | Interval | Action |
|-------|----------|--------|
| `_pollTimer` | 30 s | **Group** (`isGroup == true`): `socialApiClient.getGroup(groupId)` → `setState(_liveGroup = updated)`, skipped if `groupId` is empty. **DM** (`isGroup == false`): `socialApiClient.getDmLocation(conversationId)` → `setState(_liveGroup = Group(id: conversationId, name: _liveGroup.name, members: members))` |

Each tick also calls `_syncNavTarget()` — if a navigation is active, re-points `_navTarget` at the freshly polled member instance and calls `_refreshRoute()` so the route redraws as the target moves. If the target no longer has a location (stopped sharing), navigation auto-stops with a toast.

Location uploading (this device's own position) is handled globally by [[location_upload_service]] — `MapTab` only *reads* other members'/the peer's locations; it doesn't manage a location-upload timer of its own.

## In-App Navigation

Tapping **Navigate** on the selected member's row no longer opens Google Maps — it draws a route on the map itself, using the free [OSRM](http://project-osrm.org/) demo routing server (`https://router.project-osrm.org`), driving profile, no API key required.

| Function | Purpose |
|----------|---------|
| `_startNavigation(member)` | Sets `_navTarget`, clears prior route state, fetches the route, fits the camera to it (`fitCamera: true`) |
| `_stopNavigation()` | Clears `_navTarget` and all route state |
| `_myPosition()` | Own coordinates for the route origin — live GPS fix (`Geolocator.getCurrentPosition`, 8 s timeout, high accuracy), falling back to this device's last known location from `_liveGroup.members` if the fix fails/times out |
| `_refreshRoute({fitCamera})` | GET `router.project-osrm.org/route/v1/driving/{from};{to}?overview=full&geometries=geojson` via `_routeDio`; decodes `routes[0].geometry.coordinates` into `_routePoints`, stores `distance`/`duration`; on error, silently no-ops on background refreshes (so a flaky network doesn't spam toasts every 30 s) but shows a toast + stops navigation if the *initial* fetch (`fitCamera == true`) fails |

The route is rendered as a `PolylineLayer` (black line, white border, rounded caps/joins) beneath the `MarkerLayer`, drawn whenever `_routePoints.length >= 2`. A `_NavBanner` overlay (below the member-count chip) shows "To {name}", distance/ETA (formatted via `_NavBanner._fmtDistance`/`_fmtDuration`), and an X to stop. The Navigate button on `_SelectedMemberRow` toggles to a "Stop" label/icon while `_navTarget` matches the selected member.

## Map

- Tiles: OpenStreetMap (`https://tile.openstreetmap.org/{z}/{x}/{y}.png`) with `CancellableNetworkTileProvider`.
- Tile tint: `_lightTileBuilder` applies a `ColorFilter.matrix` to desaturate and brighten tiles.
- Initial center: first member with a location, or Dhaka `(23.8103, 90.4125)` as fallback.
- Interaction flags: all enabled (`InteractiveFlag.all`).

## Markers

| Marker | Widget | Description |
|--------|--------|-------------|
| Current user | `_MeMarker` | Pulsing black dot with scale animation |
| Other members | `_UserMarker` | `member.photoUrl` via `Image.network` (sized to match the marker's selected/unselected diameter), falling back to `_MarkerInitial` when null/on load error; enlarges when selected |

Tapping a marker calls `_selectMember(m)` → pans map to `latLng` at zoom 15.5, or shows a toast if no location.

## Overlay Elements

| Widget | Position | Purpose |
|--------|----------|---------|
| `_MemberCountChip` | Top-left | "withLocation / total on map" |
| `_NoLocationOverlay` | Centered | Shown when no member has shared a location yet (different from the location gate below — this is about *other* members, not your own device) |
| Toast | Bottom (above sheet) | Slide-fade message for location errors |
| `_BottomSheet` | Bottom | Horizontal avatar scroll + selected member detail row |

## Location Gate

`_LocationRequiredGate` — a `StatelessWidget` that **fully replaces** the map (not an overlay on top of it) when [[../../_Shared/frontend/location_status_service|location_status_service]]'s `locationAvailableNotifier` is `false`: icon, "Location Required" title, explanatory text ("Turn your location on to see where everyone is — it's required to view the map."), and an "Enable Location" button wired to `attemptEnableLocation()`. This is distinct from `_NoLocationOverlay` above (which is about other members' data, not your own device's location state) and from [[../../04_Home/frontend/home_screen|home_screen]]'s reminder banner (which never blocks) — this is the app's one hard location requirement.

## Bottom Sheet

- Horizontal `ListView` of `_AvatarChip` — shows `member.photoUrl` (falling back to `_ChipAvatarInitial`), green dot if has location, inverted colours when selected.
- `_SelectedMemberRow` (animated height) — shown for non-me selected members with location. Shows `member.photoUrl` (falling back to `_RowAvatarInitial`), name, role, and the Navigate/Stop button (see **In-App Navigation** above).

## DM Support

Since a DM has no `GroupModel`, `_liveGroup` for a DM is assembled entirely client-side from `SocialApiClient.getDmLocation(conversationId)` (backend: `SocialController.GetDmLocation`, see [[../../04_Home/backend/SocialController|SocialController]]) — which returns `[me, peer]` shaped as `List<GroupMemberDto>`, the exact same JSON shape `getGroup`/`getGroupMembers` return for group members. Because the shape matches, every widget on this screen (`_UserMarker`, `_AvatarChip`, `_SelectedMemberRow`, `_MemberCountChip`, `_membersWithLocation`) needed **zero** special-casing to support DMs — they just operate on `_liveGroup.members` regardless of where that list came from.

## Dependencies

- [[../../../../../auth/presentation/providers/auth_provider]] — `authStateProvider`
- [[../../../../home/data/social_data_provider]] — `socialApiClientProvider`
- [[../../../../home/domain/models/group]] — `Group`, `GroupMember`
- [[location_upload_service]] — global location upload (replaces per-tab timer)
- [[../../_Shared/frontend/location_status_service]] — `locationAvailableNotifier`, `attemptEnableLocation()` (drives `_LocationRequiredGate`)
- `flutter_map`, `flutter_map_cancellable_tile_provider`, `latlong2`
- `dio` — routing requests to OSRM (`_routeDio`, separate `Dio()` instance from the app's main API client)
- `geolocator` — `Geolocator.getCurrentPosition()` for own position when starting navigation
