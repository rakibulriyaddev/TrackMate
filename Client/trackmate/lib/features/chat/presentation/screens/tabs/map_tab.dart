import 'dart:async';

import 'package:dio/dio.dart';
import 'package:flutter/material.dart';
import 'package:flutter_map/flutter_map.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:geolocator/geolocator.dart';
import 'package:latlong2/latlong.dart';

import 'package:flutter_map_cancellable_tile_provider/flutter_map_cancellable_tile_provider.dart';
import 'package:trackmate/core/services/location_status_service.dart';
import 'package:trackmate/core/utils/geo_utils.dart';
import 'package:trackmate/features/auth/presentation/providers/auth_provider.dart';
import 'package:trackmate/features/home/data/social_data_provider.dart';
import 'package:trackmate/features/home/domain/models/group.dart';

// ─────────────────────────────────────────────
//  Design Tokens
// ─────────────────────────────────────────────
class _C {
  static const surface        = Color(0xFFFFFFFF);
  static const border         = Color(0xFFE8E8E8);
  static const divider        = Color(0xFFEEEEEE);
  static const background     = Color(0xFFF8F8F8);

  static const textPrimary    = Color(0xFF111111);
  static const textSecondary  = Color(0xFF666666);
  static const textTertiary   = Color(0xFFBBBBBB);

  static const iconDefault    = Color(0xFF555555);
  static const iconSubtle     = Color(0xFFAAAAAA);

  static const shadowMd       = Color(0x1A000000);
  static const shadowLg       = Color(0x26000000);

  static const mePinBg        = Color(0xFF111111);
  static const mePulse        = Color(0x1F111111);
  static const otherPinBg     = Color(0xFFFFFFFF);
  static const otherPinBorder = Color(0xFFDDDDDD);
  static const selectedRing   = Color(0xFF111111);
  static const navBtnBg       = Color(0xFF111111);
  static const sheetHandle    = Color(0xFFDDDDDD);
  static const routeLine      = Color(0xFF111111);

  static const onlineGreen    = Color(0xFF4CAF50);
  static const offlineGray    = Color(0xFFBDBDBD);
}

// ─────────────────────────────────────────────
//  MapTab
// ─────────────────────────────────────────────
class MapTab extends ConsumerStatefulWidget {
  const MapTab({
    super.key,
    required this.conversationId,
    required this.group,
    required this.groupId,
    required this.isGroup,
  });

  final String conversationId;
  final Group group;

  /// The actual GroupModel ID — used for polling location updates.
  /// Empty string for DM conversations.
  final String groupId;

  /// Whether this conversation is a group (vs. a 1:1 DM). Groups are polled
  /// internally (below); DM location data is pushed in via [group] instead —
  /// ConversationScreen owns the GetDmLocation poll so the app-bar distance
  /// subtitle and this tab share a single fetch instead of duplicating it.
  final bool isGroup;

  @override
  ConsumerState<MapTab> createState() => _MapTabState();
}

class _MapTabState extends ConsumerState<MapTab>
    with SingleTickerProviderStateMixin {
  final _mapController = MapController();
  GroupMember? _selected;

  // ── Live group data (refreshed by polling) ────
  late Group _liveGroup;

  // ── Location polling (30 s) ───────────────────
  Timer? _pollTimer;

  // ── In-app navigation (OSRM route) ────────────
  final _routeDio = Dio();
  GroupMember? _navTarget;
  List<LatLng> _routePoints = [];
  double? _routeDistanceM;
  double? _routeDurationS;
  bool _routeLoading = false;

  late AnimationController _pulseController;
  late Animation<double> _pulseAnimation;

  @override
  void initState() {
    super.initState();
    _liveGroup = widget.group;

    _pulseController = AnimationController(
      vsync: this,
      duration: const Duration(milliseconds: 1600),
    )..repeat(reverse: true);
    _pulseAnimation = Tween<double>(begin: 0.82, end: 1.18).animate(
      CurvedAnimation(parent: _pulseController, curve: Curves.easeInOut),
    );

    // Poll member locations every 30 s — groups only; DM location comes
    // from ConversationScreen via didUpdateWidget instead.
    if (widget.isGroup && widget.groupId.isNotEmpty) {
      _pollTimer = Timer.periodic(
        const Duration(seconds: 30),
        (_) => _pollLocations(),
      );
    }
  }

  @override
  void didUpdateWidget(MapTab old) {
    super.didUpdateWidget(old);
    // Accept fresh group/DM data pushed from ConversationScreen. For groups
    // this is just a courtesy sync (this tab's own poll below is the primary
    // source); for DMs it's the only source, since ConversationScreen owns
    // that poll (see the isGroup doc comment on the constructor).
    if (old.group != widget.group) {
      setState(() => _liveGroup = widget.group);
      _syncNavTarget();
    }
  }

  @override
  void dispose() {
    _pulseController.dispose();
    _pollTimer?.cancel();
    _routeDio.close();
    super.dispose();
  }

  // ── Location polling ──────────────────────────

  Future<void> _pollLocations() async {
    if (!mounted || !widget.isGroup || widget.groupId.isEmpty) return;
    try {
      final client = ref.read(socialApiClientProvider);
      final updated = await client.getGroup(widget.groupId);
      if (mounted) setState(() => _liveGroup = updated);
      if (mounted) _syncNavTarget();
    } catch (_) {
      // Silently ignore polling errors.
    }
  }

  // ── In-app navigation ─────────────────────────

  /// Re-point [_navTarget] at the freshly polled member instance and redraw
  /// the route with the new coordinates.
  void _syncNavTarget() {
    final target = _navTarget;
    if (target == null) return;
    final fresh = _liveGroup.members
        .where((m) => m.userId == target.userId)
        .toList();
    if (fresh.isEmpty || !fresh.first.hasLocation) {
      _stopNavigation();
      _showToast('${target.name} is no longer sharing their location');
      return;
    }
    _navTarget = fresh.first;
    _refreshRoute();
  }

  Future<void> _startNavigation(GroupMember member) async {
    if (!member.hasLocation) return;
    setState(() {
      _navTarget = member;
      _routePoints = [];
      _routeDistanceM = null;
      _routeDurationS = null;
      _routeLoading = true;
    });
    await _refreshRoute(fitCamera: true);
  }

  void _stopNavigation() {
    setState(() {
      _navTarget = null;
      _routePoints = [];
      _routeDistanceM = null;
      _routeDurationS = null;
      _routeLoading = false;
    });
  }

  /// Own position for routing — live GPS fix first, last uploaded location
  /// as fallback so navigation still works if the fix times out.
  Future<LatLng?> _myPosition() async {
    try {
      final pos = await Geolocator.getCurrentPosition(
        locationSettings: const LocationSettings(
          accuracy: LocationAccuracy.high,
          timeLimit: Duration(seconds: 8),
        ),
      );
      return LatLng(pos.latitude, pos.longitude);
    } catch (_) {
      final me = _liveGroup.members
          .where((m) => m.userId == _myUserId && m.hasLocation)
          .toList();
      return me.isEmpty ? null : me.first.location!.latLng;
    }
  }

  Future<void> _refreshRoute({bool fitCamera = false}) async {
    final target = _navTarget;
    if (target == null || !target.hasLocation) return;

    try {
      final from = await _myPosition();
      if (from == null) throw Exception('own position unavailable');
      final to = target.location!.latLng;

      final res = await _routeDio.get<Map<String, dynamic>>(
        'https://router.project-osrm.org/route/v1/driving/'
        '${from.longitude},${from.latitude};${to.longitude},${to.latitude}',
        queryParameters: {'overview': 'full', 'geometries': 'geojson'},
      );
      final routes = res.data?['routes'] as List? ?? [];
      if (routes.isEmpty) throw Exception('no route');
      final route = routes.first as Map<String, dynamic>;
      final coords = (route['geometry']['coordinates'] as List)
          .map((c) =>
              LatLng((c[1] as num).toDouble(), (c[0] as num).toDouble()))
          .toList();

      // Bail if navigation was cancelled or retargeted mid-fetch.
      if (!mounted || _navTarget?.userId != target.userId) return;

      setState(() {
        _routePoints = coords;
        _routeDistanceM = (route['distance'] as num).toDouble();
        _routeDurationS = (route['duration'] as num).toDouble();
        _routeLoading = false;
      });

      if (fitCamera && coords.length >= 2) {
        _mapController.fitCamera(
          CameraFit.coordinates(
            coordinates: coords,
            padding: const EdgeInsets.fromLTRB(48, 120, 48, 240),
          ),
        );
      }
    } catch (_) {
      if (!mounted || _navTarget?.userId != target.userId) return;
      setState(() => _routeLoading = false);
      // Only surface the error on the initial tap — silent on background
      // refreshes so a flaky network doesn't spam toasts every 30 s.
      if (fitCamera) {
        _stopNavigation();
        _showToast('Could not calculate a route');
      }
    }
  }

  // ── Helpers ──────────────────────────────────

  String get _myUserId =>
      ref.read(authStateProvider).valueOrNull?.userId ?? '';

  bool _isMe(GroupMember m) => m.userId == _myUserId;

  List<GroupMember> get _membersWithLocation =>
      _liveGroup.membersWithLocation;

  /// My own last-polled location, for the ambient distance caption under
  /// each member's avatar. Null if I haven't shared my location.
  LatLng? get _myLatLng {
    final mine = _liveGroup.members
        .where((m) => m.userId == _myUserId && m.hasLocation)
        .toList();
    return mine.isEmpty ? null : mine.first.location!.latLng;
  }

  String? _distanceLabelFor(GroupMember m) {
    final myLatLng = _myLatLng;
    if (myLatLng == null || !m.hasLocation) return null;
    return GeoUtils.formatDistanceStatus(
      GeoUtils.haversineMeters(myLatLng, m.location!.latLng),
      isActive: m.isActive,
      updatedAt: m.location!.updatedAt,
    );
  }

  // ── Toast ─────────────────────────────────────
  String? _toastMessage;
  bool _toastVisible = false;

  Future<void> _showToast(String message) async {
    setState(() {
      _toastMessage = message;
      _toastVisible = true;
    });
    await Future<void>.delayed(const Duration(milliseconds: 2200));
    if (mounted) setState(() => _toastVisible = false);
  }

  void _selectMember(GroupMember member) {
    setState(() => _selected = member);

    if (member.hasLocation) {
      _mapController.move(member.location!.latLng, 15.5);
    } else {
      _showToast(
        _isMe(member)
            ? 'You haven\'t shared your location yet'
            : '${member.userId} hasn\'t shared their location yet',
      );
    }
  }

  void _clearSelection() => setState(() => _selected = null);

  LatLng get _initialCenter {
    for (final m in _liveGroup.members) {
      if (m.hasLocation) return m.location!.latLng;
    }
    return const LatLng(23.8103, 90.4125); // Dhaka fallback
  }

  // ─────────────────────────────────────────────
  @override
  Widget build(BuildContext context) {
    // Viewing others' location is mandatory here — unlike home's soft
    // reminder banner, the map itself is hard-gated on the device's own
    // location being on.
    return ValueListenableBuilder<bool>(
      valueListenable: locationAvailableNotifier,
      builder: (context, available, child) =>
          available ? child! : const _LocationRequiredGate(),
      child: _buildMapContent(context),
    );
  }

  Widget _buildMapContent(BuildContext context) {
    final myUserId = _myUserId;
    final members = _liveGroup.members;
    final withLocation = _membersWithLocation;

    return Stack(
      children: [
        // ── Map ────────────────────────────────
        FlutterMap(
          mapController: _mapController,
          options: MapOptions(
            initialCenter: _initialCenter,
            initialZoom: 13.5,
            interactionOptions: const InteractionOptions(
              flags: InteractiveFlag.all,
            ),
            onTap: (_, __) => _clearSelection(),
          ),
          children: [
            TileLayer(
              urlTemplate:
                  'https://{s}.basemaps.cartocdn.com/rastertiles/voyager/{z}/{x}/{y}.png',
              subdomains: const ['a', 'b', 'c', 'd'],
              userAgentPackageName: 'com.example.trackmate',
              tileProvider: CancellableNetworkTileProvider(),
            ),
            if (_routePoints.length >= 2)
              PolylineLayer(
                polylines: [
                  Polyline(
                    points: _routePoints,
                    strokeWidth: 5,
                    color: _C.routeLine,
                    borderStrokeWidth: 2,
                    borderColor: Colors.white,
                    strokeCap: StrokeCap.round,
                    strokeJoin: StrokeJoin.round,
                  ),
                ],
              ),
            MarkerLayer(
              markers: withLocation.map((m) {
                final isMe = m.userId == myUserId;
                final isSelected = _selected?.userId == m.userId;
                return Marker(
                  point: m.location!.latLng,
                  width: isMe ? 56 : 52,
                  height: isMe ? 56 : 60,
                  child: GestureDetector(
                    onTap: () => _selectMember(m),
                    child: isMe
                        ? _MeMarker(pulseAnimation: _pulseAnimation)
                        : _UserMarker(member: m, isSelected: isSelected),
                  ),
                );
              }).toList(),
            ),
          ],
        ),

        // ── Top-left: member count chip ─────────
        Positioned(
          top: 16,
          left: 16,
          child: _MemberCountChip(
            total: members.length,
            withLocation: withLocation.length,
          ),
        ),

        // ── Navigation banner ───────────────────
        if (_navTarget != null)
          Positioned(
            top: 64,
            left: 16,
            right: 16,
            child: _NavBanner(
              targetName: _navTarget!.name,
              loading: _routeLoading,
              distanceM: _routeDistanceM,
              durationS: _routeDurationS,
              onStop: _stopNavigation,
            ),
          ),




        // ── No location empty state ─────────────
        if (withLocation.isEmpty)
          const Positioned.fill(
            child: IgnorePointer(child: _NoLocationOverlay()),
          ),

        // ── Toast — just above bottom sheet ────
        Positioned(
          left: 16,
          right: 16,
          bottom: 140, // clears the bottom sheet height
          child: AnimatedOpacity(
            opacity: _toastVisible ? 1.0 : 0.0,
            duration: const Duration(milliseconds: 200),
            child: AnimatedSlide(
              offset: _toastVisible ? Offset.zero : const Offset(0, 0.3),
              duration: const Duration(milliseconds: 200),
              curve: Curves.easeOut,
              child: IgnorePointer(
                child: Container(
                  padding: const EdgeInsets.symmetric(
                      horizontal: 16, vertical: 10),
                  decoration: BoxDecoration(
                    color: const Color(0xFF111111),
                    borderRadius: BorderRadius.circular(10),
                    boxShadow: const [
                      BoxShadow(
                        color: Color(0x33000000),
                        blurRadius: 12,
                        offset: Offset(0, 4),
                      ),
                    ],
                  ),
                  child: Row(
                    mainAxisSize: MainAxisSize.min,
                    mainAxisAlignment: MainAxisAlignment.center,
                    children: [
                      const Icon(
                        Icons.location_off_rounded,
                        size: 14,
                        color: Color(0xFFAAAAAA),
                      ),
                      const SizedBox(width: 8),
                      Flexible(
                        child: Text(
                          _toastMessage ?? '',
                          style: const TextStyle(
                            fontSize: 13,
                            color: Colors.white,
                            letterSpacing: 0.1,
                          ),
                        ),
                      ),
                    ],
                  ),
                ),
              ),
            ),
          ),
        ),

        // ── Bottom sheet ────────────────────────
        Positioned(
          left: 0,
          right: 0,
          bottom: 0,
          child: _BottomSheet(
            members: members,
            myUserId: myUserId,
            selected: _selected,
            onMemberTap: _selectMember,
            distanceLabelFor: _distanceLabelFor,
            isNavigating: _selected != null &&
                _navTarget?.userId == _selected!.userId,
            onNavigate: _selected != null &&
                    !_isMe(_selected!) &&
                    _selected!.hasLocation
                ? () {
                    if (_navTarget?.userId == _selected!.userId) {
                      _stopNavigation();
                    } else {
                      _startNavigation(_selected!);
                    }
                  }
                : null,
          ),
        ),
      ],
    );
  }
}

// ─────────────────────────────────────────────
//  Me Marker — pulsing black dot
// ─────────────────────────────────────────────
class _MeMarker extends StatelessWidget {
  const _MeMarker({required this.pulseAnimation});
  final Animation<double> pulseAnimation;

  @override
  Widget build(BuildContext context) {
    return AnimatedBuilder(
      animation: pulseAnimation,
      builder: (_, __) => Stack(
        alignment: Alignment.center,
        children: [
          Transform.scale(
            scale: pulseAnimation.value,
            child: Container(
              width: 44,
              height: 44,
              decoration: const BoxDecoration(
                shape: BoxShape.circle,
                color: _C.mePulse,
              ),
            ),
          ),
          Container(
            width: 20,
            height: 20,
            decoration: BoxDecoration(
              shape: BoxShape.circle,
              color: _C.mePinBg,
              border: Border.all(color: Colors.white, width: 2.5),
              boxShadow: const [
                BoxShadow(
                  color: Color(0x33000000),
                  blurRadius: 6,
                  offset: Offset(0, 2),
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }
}

class _MarkerInitial extends StatelessWidget {
  const _MarkerInitial(this.initials, this.isSelected);
  final String initials;
  final bool isSelected;

  @override
  Widget build(BuildContext context) {
    return Center(
      child: Text(
        initials,
        style: TextStyle(
          fontSize: isSelected ? 15 : 13,
          fontWeight: FontWeight.w600,
          color: _C.textPrimary,
          letterSpacing: -0.2,
        ),
      ),
    );
  }
}

// ─────────────────────────────────────────────
//  User Marker — avatar circle + stem + dot
// ─────────────────────────────────────────────
class _UserMarker extends StatelessWidget {
  const _UserMarker({required this.member, required this.isSelected});
  final GroupMember member;
  final bool isSelected;

  @override
  Widget build(BuildContext context) {
    final size = isSelected ? 44.0 : 36.0;
    return Column(
      mainAxisSize: MainAxisSize.min,
      children: [
        Stack(
          clipBehavior: Clip.none,
          children: [
            AnimatedContainer(
              duration: const Duration(milliseconds: 200),
              curve: Curves.easeOut,
              width: size,
              height: size,
              decoration: BoxDecoration(
                shape: BoxShape.circle,
                color: _C.otherPinBg,
                border: Border.all(
                  color: isSelected ? _C.selectedRing : _C.otherPinBorder,
                  width: isSelected ? 2.5 : 1.5,
                ),
                boxShadow: [
                  BoxShadow(
                    color: isSelected
                        ? const Color(0x33000000)
                        : const Color(0x1A000000),
                    blurRadius: isSelected ? 10 : 5,
                    offset: const Offset(0, 2),
                  ),
                ],
              ),
              child: member.photoUrl != null && member.photoUrl!.isNotEmpty
                  ? ClipOval(
                      child: Image.network(
                        member.photoUrl!,
                        fit: BoxFit.cover,
                        width: size,
                        height: size,
                        errorBuilder: (_, __, ___) =>
                            _MarkerInitial(member.initials, isSelected),
                      ),
                    )
                  : _MarkerInitial(member.initials, isSelected),
            ),
            // Active/inactive dot — green if location pulled within the
            // last minute, gray otherwise (stale doesn't count).
            if (member.hasLocation)
              Positioned(
                right: -1,
                bottom: -1,
                child: Container(
                  width: 11,
                  height: 11,
                  decoration: BoxDecoration(
                    shape: BoxShape.circle,
                    color:
                        member.isActive ? _C.onlineGreen : _C.offlineGray,
                    border: Border.all(color: _C.surface, width: 1.5),
                  ),
                ),
              ),
          ],
        ),
        // Stem
        AnimatedContainer(
          duration: const Duration(milliseconds: 200),
          width: 2,
          height: 6,
          decoration: BoxDecoration(
            color: isSelected ? _C.selectedRing : _C.otherPinBorder,
            borderRadius: BorderRadius.circular(1),
          ),
        ),
        // Base dot
        AnimatedContainer(
          duration: const Duration(milliseconds: 200),
          width: isSelected ? 6 : 5,
          height: isSelected ? 6 : 5,
          decoration: BoxDecoration(
            shape: BoxShape.circle,
            color: isSelected ? _C.selectedRing : _C.otherPinBorder,
          ),
        ),
      ],
    );
  }
}

// ─────────────────────────────────────────────
//  Share Location Button
// ─────────────────────────────────────────────
// ─────────────────────────────────────────────
//  Member Count Chip
// ─────────────────────────────────────────────
class _MemberCountChip extends StatelessWidget {
  const _MemberCountChip({
    required this.total,
    required this.withLocation,
  });
  final int total;
  final int withLocation;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 7),
      decoration: BoxDecoration(
        color: _C.surface,
        borderRadius: BorderRadius.circular(20),
        border: Border.all(color: _C.border, width: 1),
        boxShadow: const [
          BoxShadow(color: _C.shadowMd, blurRadius: 8, offset: Offset(0, 2)),
        ],
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          const Icon(Icons.people_outline_rounded,
              size: 14, color: _C.iconDefault),
          const SizedBox(width: 6),
          Text(
            '$withLocation / $total on map',
            style: const TextStyle(
              fontSize: 12,
              fontWeight: FontWeight.w500,
              color: _C.textPrimary,
              letterSpacing: 0.1,
            ),
          ),
        ],
      ),
    );
  }
}



// ─────────────────────────────────────────────
//  Nav Banner — route summary while navigating in-app
// ─────────────────────────────────────────────
class _NavBanner extends StatelessWidget {
  const _NavBanner({
    required this.targetName,
    required this.loading,
    required this.onStop,
    this.distanceM,
    this.durationS,
  });

  final String targetName;
  final bool loading;
  final double? distanceM;
  final double? durationS;
  final VoidCallback onStop;

  String get _subtitle {
    if (loading) return 'Finding route…';
    if (distanceM == null || durationS == null) return 'Route unavailable';
    return '${_fmtDistance(distanceM!)} · ${_fmtDuration(durationS!)}';
  }

  static String _fmtDistance(double m) =>
      m < 1000 ? '${m.round()} m' : '${(m / 1000).toStringAsFixed(1)} km';

  static String _fmtDuration(double s) {
    final min = (s / 60).ceil();
    if (min < 60) return '$min min';
    return '${min ~/ 60} hr ${min % 60} min';
  }

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.fromLTRB(14, 10, 8, 10),
      decoration: BoxDecoration(
        color: _C.surface,
        borderRadius: BorderRadius.circular(14),
        border: Border.all(color: _C.border, width: 1),
        boxShadow: const [
          BoxShadow(color: _C.shadowMd, blurRadius: 12, offset: Offset(0, 3)),
        ],
      ),
      child: Row(
        children: [
          Container(
            width: 32,
            height: 32,
            decoration: const BoxDecoration(
              shape: BoxShape.circle,
              color: _C.navBtnBg,
            ),
            child: const Icon(Icons.navigation_rounded,
                size: 15, color: Colors.white),
          ),
          const SizedBox(width: 10),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              mainAxisSize: MainAxisSize.min,
              children: [
                Text(
                  'To $targetName',
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: const TextStyle(
                    fontSize: 13,
                    fontWeight: FontWeight.w600,
                    color: _C.textPrimary,
                    letterSpacing: -0.1,
                  ),
                ),
                const SizedBox(height: 2),
                Text(
                  _subtitle,
                  style: const TextStyle(
                    fontSize: 11.5,
                    color: _C.textSecondary,
                    letterSpacing: 0.1,
                  ),
                ),
              ],
            ),
          ),
          IconButton(
            onPressed: onStop,
            icon: const Icon(Icons.close_rounded,
                size: 18, color: _C.iconDefault),
            visualDensity: VisualDensity.compact,
            tooltip: 'Stop navigation',
          ),
        ],
      ),
    );
  }
}

// ─────────────────────────────────────────────
//  Location Required Gate — replaces the map entirely; viewing others'
//  location is mandatory here, unlike home's non-blocking reminder banner.
// ─────────────────────────────────────────────
class _LocationRequiredGate extends StatelessWidget {
  const _LocationRequiredGate();

  @override
  Widget build(BuildContext context) {
    return Container(
      color: _C.background,
      child: Center(
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 32),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              Container(
                width: 64,
                height: 64,
                decoration: const BoxDecoration(
                  shape: BoxShape.circle,
                  color: Color(0x1AC0392B),
                ),
                child: const Icon(
                  Icons.location_off_rounded,
                  color: Color(0xFFC0392B),
                  size: 30,
                ),
              ),
              const SizedBox(height: 20),
              const Text(
                'Location Required',
                style: TextStyle(
                  fontSize: 18,
                  fontWeight: FontWeight.w700,
                  color: _C.textPrimary,
                ),
              ),
              const SizedBox(height: 8),
              const Text(
                "Turn your location on to see where everyone is — it's required to view the map.",
                textAlign: TextAlign.center,
                style: TextStyle(
                  fontSize: 13,
                  color: _C.textSecondary,
                  height: 1.5,
                ),
              ),
              const SizedBox(height: 24),
              GestureDetector(
                onTap: attemptEnableLocation,
                child: Container(
                  padding:
                      const EdgeInsets.symmetric(horizontal: 20, vertical: 12),
                  decoration: BoxDecoration(
                    color: _C.navBtnBg,
                    borderRadius: BorderRadius.circular(12),
                  ),
                  child: const Row(
                    mainAxisSize: MainAxisSize.min,
                    children: [
                      Icon(Icons.location_on_rounded,
                          color: Colors.white, size: 16),
                      SizedBox(width: 8),
                      Text(
                        'Enable Location',
                        style: TextStyle(
                          fontSize: 14,
                          fontWeight: FontWeight.w600,
                          color: Colors.white,
                        ),
                      ),
                    ],
                  ),
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

// ─────────────────────────────────────────────
//  No Location Overlay
// ─────────────────────────────────────────────
class _NoLocationOverlay extends StatelessWidget {
  const _NoLocationOverlay();

  @override
  Widget build(BuildContext context) {
    return Center(
      child: Container(
        padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 14),
        decoration: BoxDecoration(
          color: _C.surface,
          borderRadius: BorderRadius.circular(14),
          border: Border.all(color: _C.border, width: 1),
          boxShadow: const [
            BoxShadow(color: _C.shadowMd, blurRadius: 12, offset: Offset(0, 3)),
          ],
        ),
        child: Row(
          mainAxisSize: MainAxisSize.min,
          children: const [
            Icon(Icons.location_off_outlined, size: 16, color: _C.iconSubtle),
            SizedBox(width: 8),
            Text(
              'No locations shared yet',
              style: TextStyle(
                fontSize: 13,
                color: _C.textSecondary,
                letterSpacing: 0.1,
              ),
            ),
          ],
        ),
      ),
    );
  }
}

// ─────────────────────────────────────────────
//  Bottom Sheet
// ─────────────────────────────────────────────
class _BottomSheet extends StatelessWidget {
  const _BottomSheet({
    required this.members,
    required this.myUserId,
    required this.selected,
    required this.onMemberTap,
    required this.distanceLabelFor,
    this.isNavigating = false,
    this.onNavigate,
  });

  final List<GroupMember> members;
  final String myUserId;
  final GroupMember? selected;
  final ValueChanged<GroupMember> onMemberTap;
  final String? Function(GroupMember) distanceLabelFor;
  final bool isNavigating;
  final VoidCallback? onNavigate;

  bool get _showDetail =>
      selected != null &&
      selected!.userId != myUserId &&
      selected!.hasLocation;

  @override
  Widget build(BuildContext context) {
    return Container(
      decoration: const BoxDecoration(
        color: _C.surface,
        borderRadius: BorderRadius.vertical(top: Radius.circular(20)),
        boxShadow: [
          BoxShadow(
              color: _C.shadowLg, blurRadius: 20, offset: Offset(0, -4)),
        ],
      ),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          // Handle
          Container(
            margin: const EdgeInsets.only(top: 10, bottom: 4),
            width: 36,
            height: 3.5,
            decoration: BoxDecoration(
              color: _C.sheetHandle,
              borderRadius: BorderRadius.circular(2),
            ),
          ),

          // Selected member detail row
          AnimatedSize(
            duration: const Duration(milliseconds: 240),
            curve: Curves.easeOut,
            child: _showDetail
                ? _SelectedMemberRow(
                    member: selected!,
                    isNavigating: isNavigating,
                    onNavigate: onNavigate,
                  )
                : const SizedBox.shrink(),
          ),

          if (_showDetail)
            Container(
              height: 1,
              color: _C.divider,
              margin: const EdgeInsets.symmetric(horizontal: 20),
            ),

          // Horizontal member avatar list
          SizedBox(
            height: 100,
            child: ListView.builder(
              scrollDirection: Axis.horizontal,
              padding: const EdgeInsets.fromLTRB(16, 12, 16, 8),
              itemCount: members.length,
              itemBuilder: (_, i) {
                final m = members[i];
                final isMe = m.userId == myUserId;
                return _AvatarChip(
                  member: m,
                  isMe: isMe,
                  isSelected: selected?.userId == m.userId,
                  distanceLabel: isMe ? null : distanceLabelFor(m),
                  onTap: () => onMemberTap(m),
                );
              },
            ),
          ),

          SizedBox(height: MediaQuery.of(context).padding.bottom + 8),
        ],
      ),
    );
  }
}

class _RowAvatarInitial extends StatelessWidget {
  const _RowAvatarInitial(this.initials);
  final String initials;

  @override
  Widget build(BuildContext context) {
    return Center(
      child: Text(
        initials,
        style: const TextStyle(
          fontSize: 15,
          fontWeight: FontWeight.w600,
          color: _C.textPrimary,
        ),
      ),
    );
  }
}

// ─────────────────────────────────────────────
//  Selected Member Row
// ─────────────────────────────────────────────
class _SelectedMemberRow extends StatelessWidget {
  const _SelectedMemberRow({
    required this.member,
    this.isNavigating = false,
    this.onNavigate,
  });
  final GroupMember member;
  final bool isNavigating;
  final VoidCallback? onNavigate;

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.fromLTRB(20, 12, 20, 14),
      child: Row(
        children: [
          // Avatar
          Container(
            width: 40,
            height: 40,
            decoration: BoxDecoration(
              shape: BoxShape.circle,
              color: _C.background,
              border: Border.all(color: _C.border, width: 1),
            ),
            child: member.photoUrl != null && member.photoUrl!.isNotEmpty
                ? ClipOval(
                    child: Image.network(
                      member.photoUrl!,
                      fit: BoxFit.cover,
                      width: 40,
                      height: 40,
                      errorBuilder: (_, __, ___) =>
                          _RowAvatarInitial(member.initials),
                    ),
                  )
                : _RowAvatarInitial(member.initials),
          ),
          const SizedBox(width: 12),
          // Name + role + status
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              mainAxisSize: MainAxisSize.min,
              children: [
                Text(
                  member.name,
                  style: const TextStyle(
                    fontSize: 14,
                    fontWeight: FontWeight.w600,
                    color: _C.textPrimary,
                    letterSpacing: -0.2,
                  ),
                ),
                const SizedBox(height: 3),
                Row(
                  children: [
                    Container(
                      width: 6,
                      height: 6,
                      decoration: const BoxDecoration(
                        shape: BoxShape.circle,
                        color: Color(0xFF4CAF50),
                      ),
                    ),
                    const SizedBox(width: 5),
                    Text(
                      member.roleLabel,
                      style: const TextStyle(
                        fontSize: 11,
                        color: _C.textTertiary,
                        letterSpacing: 0.1,
                      ),
                    ),
                  ],
                ),
              ],
            ),
          ),
          // Navigate button
          MouseRegion(
            cursor: SystemMouseCursors.click,
            child: GestureDetector(
              onTap: onNavigate,
              child: Container(
                padding:
                    const EdgeInsets.symmetric(horizontal: 14, vertical: 9),
                decoration: BoxDecoration(
                  color: _C.navBtnBg,
                  borderRadius: BorderRadius.circular(10),
                ),
                child: Row(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    Icon(
                      isNavigating
                          ? Icons.close_rounded
                          : Icons.navigation_rounded,
                      size: 13,
                      color: Colors.white,
                    ),
                    const SizedBox(width: 5),
                    Text(
                      isNavigating ? 'Stop' : 'Navigate',
                      style: const TextStyle(
                        fontSize: 12,
                        fontWeight: FontWeight.w500,
                        color: Colors.white,
                        letterSpacing: 0.2,
                      ),
                    ),
                  ],
                ),
              ),
            ),
          ),
        ],
      ),
    );
  }
}

class _ChipAvatarInitial extends StatelessWidget {
  const _ChipAvatarInitial(this.initials, this.isSelected);
  final String initials;
  final bool isSelected;

  @override
  Widget build(BuildContext context) {
    return Center(
      child: Text(
        initials,
        style: TextStyle(
          fontSize: 15,
          fontWeight: FontWeight.w600,
          color: isSelected ? Colors.white : _C.textPrimary,
          letterSpacing: -0.2,
        ),
      ),
    );
  }
}

// ─────────────────────────────────────────────
//  Avatar Chip (bottom scroll)
// ─────────────────────────────────────────────
class _AvatarChip extends StatelessWidget {
  const _AvatarChip({
    required this.member,
    required this.isMe,
    required this.isSelected,
    required this.onTap,
    this.distanceLabel,
  });

  final GroupMember member;
  final bool isMe;
  final bool isSelected;
  final String? distanceLabel;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    return MouseRegion(
      cursor: SystemMouseCursors.click,
      child: GestureDetector(
        onTap: onTap,
        child: Padding(
          padding: const EdgeInsets.only(right: 14),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              Stack(
                clipBehavior: Clip.none,
                children: [
                  AnimatedContainer(
                    duration: const Duration(milliseconds: 200),
                    width: 44,
                    height: 44,
                    decoration: BoxDecoration(
                      shape: BoxShape.circle,
                      color: isSelected ? _C.textPrimary : _C.background,
                      border: Border.all(
                        color: isSelected ? _C.textPrimary : _C.border,
                        width: isSelected ? 2 : 1,
                      ),
                      boxShadow: isSelected
                          ? const [
                              BoxShadow(
                                color: Color(0x22000000),
                                blurRadius: 6,
                                offset: Offset(0, 2),
                              )
                            ]
                          : null,
                    ),
                    child: member.photoUrl != null && member.photoUrl!.isNotEmpty
                        ? ClipOval(
                            child: Image.network(
                              member.photoUrl!,
                              fit: BoxFit.cover,
                              width: 44,
                              height: 44,
                              errorBuilder: (_, __, ___) => _ChipAvatarInitial(
                                  member.initials, isSelected),
                            ),
                          )
                        : _ChipAvatarInitial(member.initials, isSelected),
                  ),
                  // Active/inactive dot — green if location pulled within
                  // the last minute, gray otherwise (stale doesn't count).
                  if (member.hasLocation)
                    Positioned(
                      right: 0,
                      bottom: 0,
                      child: Container(
                        width: 10,
                        height: 10,
                        decoration: BoxDecoration(
                          shape: BoxShape.circle,
                          color: member.isActive
                              ? _C.onlineGreen
                              : _C.offlineGray,
                          border:
                              Border.all(color: _C.surface, width: 1.5),
                        ),
                      ),
                    ),
                ],
              ),
              const SizedBox(height: 5),
              Text(
                isMe ? 'You' : member.name,
                style: TextStyle(
                  fontSize: 10,
                  fontWeight:
                      isSelected ? FontWeight.w600 : FontWeight.w400,
                  color: isSelected ? _C.textPrimary : _C.textTertiary,
                  letterSpacing: 0.1,
                ),
                overflow: TextOverflow.ellipsis,
              ),
              if (distanceLabel != null) ...[
                const SizedBox(height: 1),
                Text(
                  distanceLabel!,
                  style: TextStyle(
                    fontSize: 9,
                    color: isSelected ? _C.textSecondary : _C.textTertiary,
                    letterSpacing: 0.1,
                  ),
                ),
              ],
            ],
          ),
        ),
      ),
    );
  }
}