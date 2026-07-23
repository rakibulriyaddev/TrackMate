---
title: map_tab.dart
type: file
dart_path: lib/features/chat/presentation/screens/tabs/map_tab.dart
---

# map_tab.dart

## Purpose

The Map tab inside `ConversationScreen`. Renders a live OpenStreetMap with member location pins and a bottom sheet listing all group members, each captioned with straight-line distance from the caller. Works for **both groups and DMs** — but the two now get their live data very differently (see **Polling** below): groups are polled by this widget itself; DMs are fed by [[../../05_Conversation/frontend/conversation_screen|conversation_screen.dart]], which owns the single `GetDmLocation` poll shared with the AppBar's distance subtitle.

This is the **one place in the app where location is genuinely mandatory** — viewing others' live location requires your own location to be on. Everywhere else (home, splash) location is a non-blocking reminder at most; see [[../../02_LocationPermission/_index|02_LocationPermission]].

## Key Class

**`MapTab`** — `ConsumerStatefulWidget`

| Param | Type | Description |
|-------|------|-------------|
| `conversationId` | `String` | The conversation ID |
| `group` | `Group` | Live group/DM member data. For groups, an initial value from `ConversationScreen`'s `_groupProvider`, then kept fresh by this widget's own `_pollLocations`. For DMs, **entirely** sourced from `ConversationScreen`'s `_dmGroup` field (see [[../../05_Conversation/frontend/conversation_screen\|conversation_screen.dart]]'s DM Location Polling) — this widget never calls `getDmLocation` itself. |
| `groupId` | `String` | The actual MongoDB group ID. Empty for DMs. |
| `isGroup` | `bool` | Whether this conversation is a group vs. a 1:1 DM. Groups: this widget polls internally. DMs: no internal poll — `didUpdateWidget` adopts whatever `group` the parent pushes. |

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

- `initState` — starts `_pollTimer` **only for groups** (`widget.isGroup && widget.groupId.isNotEmpty`); initialises pulse animation. No DM-specific initial fetch here anymore — `ConversationScreen` already fetches immediately in its own `initState`, and pushes the result in via `didUpdateWidget` as soon as this widget builds.
- `didUpdateWidget` — accepts fresh `Group` data pushed from `ConversationScreen` for **both** groups and DMs now (`if (old.group != widget.group)`), calling `setState(_liveGroup = widget.group)` and `_syncNavTarget()`. This used to be gated to `isGroup` only, because DMs previously got a fresh, un-cached placeholder `Group` on every parent rebuild, which would stomp real polled data. That's no longer a risk: `ConversationScreen._dmGroup` is now a **stable field** reused across rebuilds and only replaced when a real `_fetchDmLocation` tick resolves, so `old.group != widget.group` for a DM is true only on genuine new data, same as it already was for groups (whose `group` comes from a cached `FutureProvider`).
- `dispose` — cancels `_pollTimer`, disposes `_pulseController`, closes `_routeDio`.
- `build()` — wraps everything in `ValueListenableBuilder<bool>(valueListenable: locationAvailableNotifier, ...)`: when `false`, renders `_LocationRequiredGate` **instead of** the map entirely; when `true`, renders the `child` (the actual map content, extracted into `_buildMapContent(BuildContext)` so it can be passed as the builder's `child` and not rebuild on every notifier tick).

## Polling

| Timer | Interval | Action |
|-------|----------|--------|
| `_pollTimer` | 30 s | **Groups only**: `socialApiClient.getGroup(groupId)` → `setState(_liveGroup = updated)` → `_syncNavTarget()`. No-ops immediately if `!widget.isGroup \|\| widget.groupId.isEmpty`. |

DM location no longer has a timer *in this file* — it arrives via `didUpdateWidget` whenever `ConversationScreen`'s own 30s `_dmLocationTimer` resolves (see [[../../05_Conversation/frontend/conversation_screen|conversation_screen.dart]]). This fixes a real duplicate-polling bug: both this widget and `ConversationScreen` previously called `getDmLocation` on independent 30s timers, and since `TabBarView` keeps both `ChatTab` and `MapTab` mounted simultaneously (not lazy), that meant two identical requests per tick for the whole time a DM conversation was open.

`_syncNavTarget()` (called from both the group poll and `didUpdateWidget` now) — if a navigation is active, re-points `_navTarget` at the freshly-arrived member instance and calls `_refreshRoute()` so the route redraws as the target moves. If the target no longer has a location (stopped sharing), navigation auto-stops with a toast.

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

- Tiles: CartoDB Voyager raster tiles (`https://{s}.basemaps.cartocdn.com/rastertiles/voyager/{z}/{x}/{y}.png`, `subdomains: ['a','b','c','d']` for round-robin load spreading) with `CancellableNetworkTileProvider`. Previously raw OpenStreetMap tiles (`tile.openstreetmap.org`) with a custom `_lightTileBuilder` `ColorFilter.matrix` to desaturate/brighten them — Voyager's tiles are already light/muted by design, so the tint builder was removed entirely along with the OSM URL.
- Initial center: first member with a location, or Dhaka `(23.8103, 90.4125)` as fallback.
- Interaction flags: all enabled (`InteractiveFlag.all`).

## Markers

| Marker | Widget | Description |
|--------|--------|-------------|
| Current user | `_MeMarker` | Pulsing black dot with scale animation |
| Other members | `_UserMarker` | `member.photoUrl` via `Image.network` (sized to match the marker's selected/unselected diameter), falling back to `_MarkerInitial` when null/on load error; enlarges when selected. Shows a green/gray presence dot bottom-right whenever `member.hasLocation` — green if `member.isActive` (location pulled within the last minute), gray otherwise; a present-but-stale location still shows the dot, just gray. |

Tapping a marker calls `_selectMember(m)` → pans map to `latLng` at zoom 15.5, or shows a toast if no location — `"You haven't shared your location yet"` for self, `"{member.name} hasn't shared their location yet"` for others (previously showed the raw `member.userId` instead of the display name).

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

- Horizontal `ListView` of `_AvatarChip` — shows `member.photoUrl` (falling back to `_ChipAvatarInitial`), a presence dot when `member.hasLocation` (green if `member.isActive`, gray if stale — same rule as `_UserMarker`), inverted colours when selected, and (new) a distance caption under the name for every non-me member — see **Distance Captions** below.
- `_SelectedMemberRow` (animated height) — shown for non-me selected members with location. Shows `member.photoUrl` (falling back to `_RowAvatarInitial`), name, and the Navigate/Stop button (see **In-App Navigation** above). Does *not* show the distance caption — that's ambient, avatar-strip-only (see below); this row is about the navigate action, not "how far". Previously also rendered a hardcoded-green status dot and a role-label tag next to the name — both were removed entirely: the dot was always green regardless of the member's real active/stale state (misleading, and redundant with the avatar-strip's own correctly-colored presence dot), and the role tag is meaningless in a DM (no real member roles outside a group).

## Distance Captions

Ambient "how far away" text under each non-me avatar in the bottom-sheet strip — always visible, no tap required (distinct from the in-app-navigation route distance, which only appears after tapping Navigate).

- `_MapTabState._myLatLng` (getter) — finds this device's own entry in `_liveGroup.members` by `userId == _myUserId` and returns its `LatLng`, or `null` if not sharing.
- `_MapTabState._distanceLabelFor(GroupMember m)` — `null` if `_myLatLng` is null or `m` has no location; otherwise `GeoUtils.formatDistanceStatus(haversineMeters(myLatLng, m.location!.latLng), isActive: m.isActive, updatedAt: m.location!.updatedAt)` — e.g. `"1.1 km away (now)"` while `m.isActive`, `"1.1 km away (5 min ago)"` once stale (see [[../../../_Shared/frontend/geo_utils|geo_utils.dart]]). Previously distance-only with no `"away"`/status suffix — now matches the DM AppBar subtitle's format exactly.
- Threaded through `_BottomSheet(distanceLabelFor: _distanceLabelFor)` → `_AvatarChip(distanceLabel: isMe ? null : distanceLabelFor(m))` → rendered as a small `Text` under the name/`_AvatarChip`'s existing caption.
- The avatar-strip `SizedBox` height was bumped from `88` to `100` to fit the extra line — the original height caused a `RenderFlex` overflow (~9px) once distance captions were added for members with a location.

Uses this device's **last-polled** position from `_liveGroup` (not a fresh GPS read) — cheap, no extra location fetches, consistent with everything else on this screen already relying on polled data for markers.

## DM Support

A DM has no `GroupModel`, so `_liveGroup` for a DM is assembled from `SocialApiClient.getDmLocation(conversationId)` (backend: `SocialController.GetDmLocation`, see [[../../04_Home/backend/SocialController|SocialController]]) — which returns `[me, peer]` shaped as `List<GroupMemberDto>`, the exact same JSON shape `getGroup`/`getGroupMembers` return for group members. **This widget no longer calls that endpoint itself** (see **Polling** above) — `ConversationScreen` owns the fetch and pushes the result in via `group`/`didUpdateWidget`. Because the shape matches, every widget on this screen (`_UserMarker`, `_AvatarChip`, `_SelectedMemberRow`, `_MemberCountChip`, `_membersWithLocation`, the new distance captions) needed **zero** special-casing to support DMs — they just operate on `_liveGroup.members` regardless of where that list came from or which side fetched it.

## Dependencies

- [[../../../../../auth/presentation/providers/auth_provider]] — `authStateProvider` (`_myUserId`, used by `_isMe`/`_myLatLng`)
- [[../../../../home/data/social_data_provider]] — `socialApiClientProvider`
- [[../../../../home/domain/models/group]] — `Group`, `GroupMember`
- [[../../_Shared/frontend/geo_utils]] — `GeoUtils.haversineMeters`/`formatDistanceStatus` for the distance captions
- [[location_upload_service]] — global location upload (replaces per-tab timer)
- [[../../_Shared/frontend/location_status_service]] — `locationAvailableNotifier`, `attemptEnableLocation()` (drives `_LocationRequiredGate`)
- `flutter_map`, `flutter_map_cancellable_tile_provider`, `latlong2`
- `dio` — routing requests to OSRM (`_routeDio`, separate `Dio()` instance from the app's main API client)
- `geolocator` — `Geolocator.getCurrentPosition()` for own position when starting navigation
