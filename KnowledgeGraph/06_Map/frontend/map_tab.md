---
title: map_tab.dart
type: file
dart_path: lib/features/chat/presentation/screens/tabs/map_tab.dart
---

# map_tab.dart

## Purpose

The Map tab inside `ConversationScreen`. Renders a live OpenStreetMap with member location pins and a bottom sheet listing all group members. Only active for group conversations — `groupId` is empty for DMs and polling is skipped.

This is the **one place in the app where location is genuinely mandatory** — viewing others' live location requires your own location to be on. Everywhere else (home, splash) location is a non-blocking reminder at most; see [[../../02_LocationPermission/_index|02_LocationPermission]].

## Key Class

**`MapTab`** — `ConsumerStatefulWidget`

| Param | Type | Description |
|-------|------|-------------|
| `conversationId` | `String` | The conversation ID (informational) |
| `group` | `Group` | Initial group data (passed from `ConversationScreen`) |
| `groupId` | `String` | The actual MongoDB group ID. Empty for DMs (disables polling). |

## State (`_MapTabState`)

| Field | Purpose |
|-------|---------|
| `_mapController` | `MapController` — programmatic map centering |
| `_selected` | `GroupMember?` — currently tapped member |
| `_liveGroup` | `Group` — refreshed by polling; starts as `widget.group` |
| `_pollTimer` | `Timer?` — calls `_pollLocations()` every 30 s (groups only) |
| `_pulseController` | `AnimationController` — drives me-pin pulse (1.6 s repeat) |
| `_pulseAnimation` | `Tween(0.82 → 1.18)` — scale animation for me-marker |

## Lifecycle

- `initState` — starts `_pollTimer` (groups only); initialises pulse animation.
- `didUpdateWidget` — accepts fresh `Group` data pushed from `ConversationScreen` (`setState(_liveGroup = widget.group)`).
- `dispose` — cancels `_pollTimer` and disposes `_pulseController`.
- `build()` — wraps everything in `ValueListenableBuilder<bool>(valueListenable: locationAvailableNotifier, ...)`: when `false`, renders `_LocationRequiredGate` **instead of** the map entirely; when `true`, renders the `child` (the actual map content, extracted into `_buildMapContent(BuildContext)` so it can be passed as the builder's `child` and not rebuild on every notifier tick).

## Polling

| Timer | Interval | Action |
|-------|----------|--------|
| `_pollTimer` | 30 s | `socialApiClient.getGroup(groupId)` → `setState(_liveGroup)` |

Polling is skipped entirely when `groupId.isEmpty` (DM conversations). Location uploading is handled globally by [[location_upload_service]] — `MapTab` no longer manages a location-upload timer.

## Map

- Tiles: OpenStreetMap (`https://tile.openstreetmap.org/{z}/{x}/{y}.png`) with `CancellableNetworkTileProvider`.
- Tile tint: `_lightTileBuilder` applies a `ColorFilter.matrix` to desaturate and brighten tiles.
- Initial center: first member with a location, or Dhaka `(23.8103, 90.4125)` as fallback.
- Interaction flags: all enabled (`InteractiveFlag.all`).

## Markers

| Marker | Widget | Description |
|--------|--------|-------------|
| Current user | `_MeMarker` | Pulsing black dot with scale animation |
| Other members | `_UserMarker` | Initials circle + stem + base dot; enlarges when selected |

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

- Horizontal `ListView` of `_AvatarChip` — shows initials, green dot if has location, inverted colours when selected.
- `_SelectedMemberRow` (animated height) — shown for non-me selected members with location. Contains name, role, and "Navigate" button (currently a stub — `url_launcher` is commented out).

## Dependencies

- [[../../../../../auth/presentation/providers/auth_provider]] — `authStateProvider`
- [[../../../../home/data/social_data_provider]] — `socialApiClientProvider`
- [[../../../../home/domain/models/group]] — `Group`, `GroupMember`
- [[location_upload_service]] — global location upload (replaces per-tab timer)
- [[../../_Shared/frontend/location_status_service]] — `locationAvailableNotifier`, `attemptEnableLocation()` (drives `_LocationRequiredGate`)
- `flutter_map`, `flutter_map_cancellable_tile_provider`, `latlong2`
