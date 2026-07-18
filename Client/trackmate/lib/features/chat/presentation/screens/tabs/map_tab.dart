import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_map/flutter_map.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:latlong2/latlong.dart';

import 'package:flutter_map_cancellable_tile_provider/flutter_map_cancellable_tile_provider.dart';
import 'package:trackmate/core/services/location_status_service.dart';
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

  /// Whether this conversation is a group (vs. a 1:1 DM). DMs poll
  /// GET conversations/{id}/location instead of a GroupModel.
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

    // Poll member locations every 30 s.
    if (widget.isGroup ? widget.groupId.isNotEmpty : true) {
      _pollTimer = Timer.periodic(
        const Duration(seconds: 30),
        (_) => _pollLocations(),
      );
    }
    // DMs have no pre-fetched group data — fetch immediately rather than
    // waiting up to 30s for the first poll.
    if (!widget.isGroup) _pollLocations();
  }

  @override
  void didUpdateWidget(MapTab old) {
    super.didUpdateWidget(old);
    // Accept fresh group data pushed from ConversationScreen. DMs manage
    // _liveGroup entirely via polling — widget.group is just an inert
    // placeholder there (a new empty instance every parent rebuild), so
    // syncing from it would stomp the real data _pollLocations just fetched.
    if (widget.isGroup && old.group != widget.group) {
      setState(() => _liveGroup = widget.group);
    }
  }

  @override
  void dispose() {
    _pulseController.dispose();
    _pollTimer?.cancel();
    super.dispose();
  }

  // ── Location polling ──────────────────────────

  Future<void> _pollLocations() async {
    if (!mounted) return;
    try {
      final client = ref.read(socialApiClientProvider);
      if (widget.isGroup) {
        if (widget.groupId.isEmpty) return;
        final updated = await client.getGroup(widget.groupId);
        if (mounted) setState(() => _liveGroup = updated);
      } else {
        final members = await client.getDmLocation(widget.conversationId);
        if (mounted) {
          setState(() => _liveGroup = Group(
                id: widget.conversationId,
                name: _liveGroup.name,
                members: members,
              ));
        }
      }
    } catch (_) {
      // Silently ignore polling errors.
    }
  }

  // ── Helpers ──────────────────────────────────

  String get _myUserId =>
      ref.read(authStateProvider).valueOrNull?.userId ?? '';

  bool _isMe(GroupMember m) => m.userId == _myUserId;

  List<GroupMember> get _membersWithLocation =>
      _liveGroup.membersWithLocation;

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

void _openGoogleMaps(GroupMember member) {
    if (!member.hasLocation) return;
    // Uncomment once url_launcher is added:
    // final uri = Uri.parse(
    //   'https://www.google.com/maps/dir/?api=1'
    //   '&destination=${member.location!.latitude},${member.location!.longitude}',
    // );
    // launchUrl(uri, mode: LaunchMode.externalApplication);
  }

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
              urlTemplate: 'https://tile.openstreetmap.org/{z}/{x}/{y}.png',
              userAgentPackageName: 'com.example.trackmate',
              tileProvider: CancellableNetworkTileProvider(),
              tileBuilder: _lightTileBuilder,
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
            onNavigate: _selected != null &&
                    !_isMe(_selected!) &&
                    _selected!.hasLocation
                ? () => _openGoogleMaps(_selected!)
                : null,
          ),
        ),
      ],
    );
  }
}

// ─────────────────────────────────────────────
//  Tile tint — lighter, less saturated OSM tiles
// ─────────────────────────────────────────────
Widget _lightTileBuilder(
    BuildContext context, Widget tile, TileImage tileImage) {
  return ColorFiltered(
    colorFilter: const ColorFilter.matrix([
      0.94, 0,    0,    0, 10,
      0,    0.94, 0,    0, 10,
      0,    0,    0.94, 0, 10,
      0,    0,    0,    1,  0,
    ]),
    child: tile,
  );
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
    return Column(
      mainAxisSize: MainAxisSize.min,
      children: [
        AnimatedContainer(
          duration: const Duration(milliseconds: 200),
          curve: Curves.easeOut,
          width: isSelected ? 44 : 36,
          height: isSelected ? 44 : 36,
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
                    width: isSelected ? 44 : 36,
                    height: isSelected ? 44 : 36,
                    errorBuilder: (_, __, ___) =>
                        _MarkerInitial(member.initials, isSelected),
                  ),
                )
              : _MarkerInitial(member.initials, isSelected),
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
    this.onNavigate,
  });

  final List<GroupMember> members;
  final String myUserId;
  final GroupMember? selected;
  final ValueChanged<GroupMember> onMemberTap;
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
            height: 88,
            child: ListView.builder(
              scrollDirection: Axis.horizontal,
              padding: const EdgeInsets.fromLTRB(16, 12, 16, 8),
              itemCount: members.length,
              itemBuilder: (_, i) {
                final m = members[i];
                return _AvatarChip(
                  member: m,
                  isMe: m.userId == myUserId,
                  isSelected: selected?.userId == m.userId,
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
  const _SelectedMemberRow({required this.member, this.onNavigate});
  final GroupMember member;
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
                  children: const [
                    Icon(Icons.navigation_rounded,
                        size: 13, color: Colors.white),
                    SizedBox(width: 5),
                    Text(
                      'Navigate',
                      style: TextStyle(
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
  });

  final GroupMember member;
  final bool isMe;
  final bool isSelected;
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
                  // Location dot indicator
                  if (member.hasLocation)
                    Positioned(
                      right: 0,
                      bottom: 0,
                      child: Container(
                        width: 10,
                        height: 10,
                        decoration: BoxDecoration(
                          shape: BoxShape.circle,
                          color: const Color(0xFF4CAF50),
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
            ],
          ),
        ),
      ),
    );
  }
}