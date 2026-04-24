---
title: map_tab.dart
type: file
dart_path: lib/features/chat/presentation/screens/tabs/map_tab.dart
---

# map_tab.dart

## Purpose

The Map tab inside `ConversationScreen`. Renders a live OpenStreetMap with member location pins, a location-sharing toggle, and a bottom sheet listing all group members. Only active for group conversations — `groupId` is empty for DMs and polling is skipped.

## Key Class

**`MapTab`** — `ConsumerStatefulWidget`

| Param | Type | Description |
|-------|------|-------------|
| `conversationId` | `String` | The conversation ID (informational) |
| `group` | `Group` | Initial group data (passed from `ConversationScreen`) |
| `groupId` | `String` | The actual MongoDB group ID. Empty for DMs (disables map features). |

## State (`_MapTabState`)

| Field | Purpose |
|-------|---------|
| `_mapController` | `MapController` — programmatic map centering |
| `_selected` | `GroupMember?` — currently tapped member |
| `_liveGroup` | `Group` — refreshed by polling; starts as `widget.group` |
| `_sharingLocation` | `bool` — toggle state |
| `_locationTimer` | `Timer?` — uploads location every 15 s while sharing |
| `_pollTimer` | `Timer?` — calls `_pollLocations()` every 10 s (groups only) |
| `_pulseController` | `AnimationController` — drives me-pin pulse (1.6 s repeat) |

## Polling Timers

| Timer | Interval | Action |
|-------|----------|--------|
| `_pollTimer` | 10 s | `client.getGroup(groupId)` → `setState(_liveGroup)` |
| `_locationTimer` | 15 s | `client.updateLocation(lat, lng, accuracy)` |

Both timers start in `initState()`. `_locationTimer` only starts when the user taps "Share". `_pollTimer` only starts when `groupId.isNotEmpty`.

## Location Sharing Flow

1. User taps `_ShareLocationButton`.
2. `_startSharing()` checks `Geolocator.checkPermission()`. Shows toast if denied.
3. Calls `_uploadLocation()` immediately, then starts `_locationTimer` (every 15 s).
4. `_stopSharing()` cancels the timer and sets `_sharingLocation = false`.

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
| `_ShareLocationButton` | Top-right | Toggle sharing; black when active |
| `_NoLocationOverlay` | Centered | Shown when no member has a location |
| Toast | Bottom (above sheet) | Slide-fade message for permission/location errors |
| `_BottomSheet` | Bottom | Horizontal avatar scroll + selected member detail row |

## Bottom Sheet

- Horizontal `ListView` of `_AvatarChip` — shows initials, green dot if has location, inverted colors when selected.
- `_SelectedMemberRow` (animated height) — shows for non-me selected members with location. Contains name, role, and "Navigate" button.
- Navigate button calls `_openGoogleMaps()` — currently stub (url_launcher commented out).

## Dependencies

- [[../../../../../auth/presentation/providers/auth_provider]] — `authStateProvider`
- [[../../../../home/data/social_data_provider]] — `socialApiClientProvider`
- [[../../../../home/domain/models/group]] — `Group`, `GroupMember`
- `flutter_map`, `flutter_map_cancellable_tile_provider`, `geolocator`, `latlong2`
