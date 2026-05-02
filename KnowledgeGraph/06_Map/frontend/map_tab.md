---
title: map_tab.dart
type: file
dart_path: lib/features/chat/presentation/screens/tabs/map_tab.dart
---

# map_tab.dart

## Purpose

The Map tab inside `ConversationScreen`. Renders a live OpenStreetMap with member location pins and a bottom sheet listing all group members. Only active for group conversations — `groupId` is empty for DMs and polling is skipped.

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
| `_NoLocationOverlay` | Centered | Shown when no member has a location |
| Toast | Bottom (above sheet) | Slide-fade message for location errors |
| `_BottomSheet` | Bottom | Horizontal avatar scroll + selected member detail row |

## Bottom Sheet

- Horizontal `ListView` of `_AvatarChip` — shows initials, green dot if has location, inverted colours when selected.
- `_SelectedMemberRow` (animated height) — shown for non-me selected members with location. Contains name, role, and "Navigate" button (currently a stub — `url_launcher` is commented out).

## Dependencies

- [[../../../../../auth/presentation/providers/auth_provider]] — `authStateProvider`
- [[../../../../home/data/social_data_provider]] — `socialApiClientProvider`
- [[../../../../home/domain/models/group]] — `Group`, `GroupMember`
- [[location_upload_service]] — global location upload (replaces per-tab timer)
- `flutter_map`, `flutter_map_cancellable_tile_provider`, `geolocator`, `latlong2`
