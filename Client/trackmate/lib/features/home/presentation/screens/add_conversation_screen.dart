import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../../core/services/location_status_service.dart';
import '../../data/social_data_provider.dart';
import '../../domain/models/friend.dart';
import '../../domain/models/nearby_user.dart';
import '../../home_routes.dart';

// ─────────────────────────────────────────────
//  Design tokens (mirrored from home_screen)
// ─────────────────────────────────────────────
class _C {
  static const bg          = Color(0xFFF0F2F5);
  static const surface     = Color(0xFFFFFFFF);
  static const surface2    = Color(0xFFE8ECF2);
  static const border      = Color(0xFFD4DAE6);
  static const accent      = Color(0xFF2C4A8F);
  static const textPrimary = Color(0xFF0F1F3D);
  static const textSub     = Color(0xFF5A6A85);
  static const textMuted   = Color(0xFFAAB4C8);
}

class AddConversationScreen extends ConsumerStatefulWidget {
  const AddConversationScreen({super.key});

  @override
  ConsumerState<AddConversationScreen> createState() =>
      _AddConversationScreenState();
}

class _AddConversationScreenState
    extends ConsumerState<AddConversationScreen> {
  final _controller = TextEditingController();
  List<Friend> _results = [];
  bool _loading = false;
  String? _error;
  String? _startingDmFor; // userId being opened
  Timer? _debounce;

  List<NearbyUser> _nearby = [];
  bool _nearbyLoading = false;
  Timer? _nearbyTimer;

  String get _nearbyCountLabel =>
      _nearby.length == 1 ? '1 person near you' : '${_nearby.length} people near you';

  @override
  void initState() {
    super.initState();
    locationAvailableNotifier.addListener(_onLocationChanged);
    _onLocationChanged();
  }

  @override
  void dispose() {
    locationAvailableNotifier.removeListener(_onLocationChanged);
    _nearbyTimer?.cancel();
    _debounce?.cancel();
    _controller.dispose();
    super.dispose();
  }

  void _onLocationChanged() {
    if (locationAvailableNotifier.value) {
      _loadNearby();
      // Same 30s cadence as the map tab / DM distance subtitle.
      _nearbyTimer ??=
          Timer.periodic(const Duration(seconds: 30), (_) => _loadNearby());
    } else {
      _nearbyTimer?.cancel();
      _nearbyTimer = null;
      if (_nearby.isNotEmpty) setState(() => _nearby = []);
    }
  }

  Future<void> _loadNearby() async {
    if (_nearbyLoading) return;
    _nearbyLoading = true;
    try {
      final client = ref.read(socialApiClientProvider);
      final nearby = await client.getNearbyUsers();
      if (mounted) setState(() => _nearby = nearby);
    } catch (_) {
      // Secondary feature — fail silently, search still works.
    } finally {
      _nearbyLoading = false;
    }
  }

  void _onQueryChanged(String q) {
    _debounce?.cancel();
    if (q.trim().isEmpty) {
      setState(() { _results = []; _error = null; _loading = false; });
      return;
    }
    _debounce = Timer(const Duration(milliseconds: 350), () => _search(q));
  }

  Future<void> _search(String q) async {
    setState(() { _loading = true; _error = null; });
    try {
      final client = ref.read(socialApiClientProvider);
      final results = await client.searchUsers(q.trim());
      setState(() { _results = results; _loading = false; });
    } catch (_) {
      setState(() { _error = 'Search failed'; _loading = false; });
    }
  }

  Future<void> _startDm(String userId) async {
    setState(() => _startingDmFor = userId);
    try {
      final client = ref.read(socialApiClientProvider);
      final conversation = await client.startDm(userId);
      ref.invalidate(conversationListProvider);
      if (mounted) {
        context.pushReplacement(
          HomeRoutes.conversationPath(conversation.conversationId),
          extra: conversation,
        );
      }
    } catch (_) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(
            content: Text('Could not open conversation'),
            behavior: SnackBarBehavior.floating,
          ),
        );
      }
    } finally {
      if (mounted) setState(() => _startingDmFor = null);
    }
  }

  void _openNearbySheet() {
    showModalBottomSheet(
      context: context,
      backgroundColor: _C.surface,
      shape: const RoundedRectangleBorder(
        borderRadius: BorderRadius.vertical(top: Radius.circular(18)),
      ),
      builder: (sheetContext) {
        return SafeArea(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              Container(
                width: 36,
                height: 4,
                margin: const EdgeInsets.only(top: 10, bottom: 4),
                decoration: BoxDecoration(
                  color: _C.border,
                  borderRadius: BorderRadius.circular(3),
                ),
              ),
              Padding(
                padding: const EdgeInsets.fromLTRB(16, 6, 16, 8),
                child: Align(
                  alignment: Alignment.centerLeft,
                  child: Text(
                    _nearbyCountLabel,
                    style: const TextStyle(
                      fontSize: 14,
                      fontWeight: FontWeight.w700,
                      color: _C.textPrimary,
                    ),
                  ),
                ),
              ),
              Flexible(
                child: ListView.builder(
                  shrinkWrap: true,
                  padding: const EdgeInsets.only(bottom: 8),
                  itemCount: _nearby.length,
                  itemBuilder: (context, index) {
                    final user = _nearby[index];
                    final isOpening = _startingDmFor == user.id;
                    return _PersonRow(
                      photoUrl: user.photoUrl,
                      avatarInitial: user.avatarInitial,
                      title: user.name,
                      subtitle: user.fullName,
                      isBusy: isOpening,
                      trailing: _DistancePill(user.distanceLabel),
                      onTap: isOpening
                          ? null
                          : () {
                              Navigator.of(sheetContext).pop();
                              _startDm(user.id);
                            },
                    );
                  },
                ),
              ),
            ],
          ),
        );
      },
    );
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: _C.bg,
      appBar: AppBar(
        backgroundColor: _C.bg,
        surfaceTintColor: Colors.transparent,
        elevation: 0,
        titleSpacing: 4,
        title: const Text(
          'New Message',
          style: TextStyle(
            fontSize: 17,
            fontWeight: FontWeight.w700,
            color: _C.textPrimary,
            letterSpacing: -0.3,
          ),
        ),
        bottom: PreferredSize(
          preferredSize: const Size.fromHeight(1),
          child: Container(height: 1, color: _C.border),
        ),
      ),
      body: Column(
        children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 14, 16, 0),
            child: TextField(
              controller: _controller,
              autofocus: true,
              onChanged: _onQueryChanged,
              style: const TextStyle(color: _C.textPrimary, fontSize: 14),
              decoration: InputDecoration(
                hintText: 'Search by name...',
                hintStyle: const TextStyle(color: _C.textMuted, fontSize: 14),
                prefixIcon: const Icon(Icons.search_rounded,
                    color: _C.textMuted, size: 20),
                filled: true,
                fillColor: _C.surface,
                contentPadding:
                    const EdgeInsets.symmetric(horizontal: 20, vertical: 12),
                enabledBorder: OutlineInputBorder(
                  borderRadius: BorderRadius.circular(12),
                  borderSide: const BorderSide(color: _C.border),
                ),
                focusedBorder: OutlineInputBorder(
                  borderRadius: BorderRadius.circular(12),
                  borderSide: BorderSide(
                      color: _C.accent.withOpacity(0.5), width: 1.5),
                ),
              ),
              cursorColor: _C.accent,
            ),
          ),
          ValueListenableBuilder<bool>(
            valueListenable: locationAvailableNotifier,
            builder: (context, locationOn, _) {
              if (!locationOn) return _buildLocationPrompt();
              if (_nearby.isNotEmpty) return _buildNearbyBanner();
              return const SizedBox.shrink();
            },
          ),
          const SizedBox(height: 8),
          Expanded(child: _buildBody()),
        ],
      ),
    );
  }

  Widget _buildLocationPrompt() {
    return Padding(
      padding: const EdgeInsets.fromLTRB(16, 12, 16, 0),
      child: Container(
        padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 12),
        decoration: BoxDecoration(
          border: Border.all(color: _C.border, width: 1),
          borderRadius: BorderRadius.circular(12),
        ),
        child: Row(
          children: [
            Container(
              width: 32,
              height: 32,
              decoration: BoxDecoration(
                color: _C.surface2,
                borderRadius: BorderRadius.circular(10),
              ),
              child: const Icon(Icons.location_off_rounded,
                  color: _C.textMuted, size: 16),
            ),
            const SizedBox(width: 12),
            Expanded(
              child: Text(
                'Allow location "all the time" to see who\'s nearby',
                style: const TextStyle(
                  fontSize: 12.5,
                  fontWeight: FontWeight.w600,
                  color: _C.textSub,
                ),
              ),
            ),
            const SizedBox(width: 8),
            TextButton(
              onPressed: () => attemptEnableLocation(context),
              style: TextButton.styleFrom(
                foregroundColor: _C.accent,
                padding: const EdgeInsets.symmetric(horizontal: 10),
                textStyle:
                    const TextStyle(fontSize: 12.5, fontWeight: FontWeight.w700),
              ),
              child: const Text('Enable'),
            ),
          ],
        ),
      ),
    );
  }

  Widget _buildNearbyBanner() {
    final closest = _nearby.first;
    return Padding(
      padding: const EdgeInsets.fromLTRB(16, 12, 16, 0),
      child: InkWell(
        borderRadius: BorderRadius.circular(12),
        onTap: _openNearbySheet,
        child: Container(
          padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 11),
          decoration: BoxDecoration(
            color: _C.accent.withOpacity(0.08),
            border: Border.all(color: _C.accent.withOpacity(0.25)),
            borderRadius: BorderRadius.circular(12),
          ),
          child: Row(
            children: [
              Container(
                width: 8,
                height: 8,
                decoration: const BoxDecoration(
                  color: _C.accent,
                  shape: BoxShape.circle,
                ),
              ),
              const SizedBox(width: 10),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      _nearbyCountLabel,
                      style: const TextStyle(
                        fontSize: 12.5,
                        fontWeight: FontWeight.w700,
                        color: _C.accent,
                      ),
                    ),
                    const SizedBox(height: 1),
                    Text(
                      'Closest: ${closest.displayName} · ${closest.distanceLabel}',
                      style: const TextStyle(fontSize: 11, color: _C.textSub),
                    ),
                  ],
                ),
              ),
              const Icon(Icons.chevron_right_rounded,
                  color: _C.accent, size: 18),
            ],
          ),
        ),
      ),
    );
  }

  Widget _buildBody() {
    if (_loading) {
      return const Center(
        child: CircularProgressIndicator(color: _C.accent, strokeWidth: 2),
      );
    }
    if (_error != null) {
      return Center(
        child: Text(_error!,
            style: const TextStyle(color: _C.textMuted, fontSize: 14)),
      );
    }
    if (_results.isEmpty) {
      return Center(
        child: Text(
          _controller.text.isEmpty ? 'Type a name to search' : 'No users found',
          style: const TextStyle(color: _C.textMuted, fontSize: 14),
        ),
      );
    }
    return ListView.builder(
      padding: EdgeInsets.zero,
      itemCount: _results.length,
      itemBuilder: (context, index) {
        final user = _results[index];
        final isOpening = _startingDmFor == user.id;
        return _PersonRow(
          photoUrl: user.photoUrl,
          avatarInitial: user.avatarInitial,
          title: user.name,
          subtitle: user.fullName,
          isBusy: isOpening,
          onTap: isOpening ? null : () => _startDm(user.id),
        );
      },
    );
  }
}

/// Shared row for a person entry — used by both the username-search results
/// and the nearby-users bottom sheet.
class _PersonRow extends StatelessWidget {
  const _PersonRow({
    required this.photoUrl,
    required this.avatarInitial,
    required this.title,
    required this.onTap,
    this.subtitle,
    this.isBusy = false,
    this.trailing,
  });

  final String? photoUrl;
  final String avatarInitial;
  final String title;
  final String? subtitle;
  final bool isBusy;
  final Widget? trailing;
  final VoidCallback? onTap;

  @override
  Widget build(BuildContext context) {
    return InkWell(
      onTap: onTap,
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 2),
        child: Container(
          decoration: const BoxDecoration(
            border: Border(
              bottom: BorderSide(color: _C.border, width: 1),
            ),
          ),
          padding: const EdgeInsets.symmetric(vertical: 12),
          child: Row(
            children: [
              Container(
                width: 46,
                height: 46,
                decoration: BoxDecoration(
                  borderRadius: BorderRadius.circular(14),
                  color: _C.accent.withOpacity(0.1),
                  border: Border.all(color: _C.accent.withOpacity(0.2)),
                ),
                child: photoUrl != null && photoUrl!.isNotEmpty
                    ? ClipRRect(
                        borderRadius: BorderRadius.circular(12.5),
                        child: Image.network(
                          photoUrl!,
                          fit: BoxFit.cover,
                          width: 46,
                          height: 46,
                          errorBuilder: (_, __, ___) =>
                              _SearchResultAvatarInitial(avatarInitial),
                        ),
                      )
                    : _SearchResultAvatarInitial(avatarInitial),
              ),
              const SizedBox(width: 14),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      title,
                      style: const TextStyle(
                        fontSize: 14,
                        fontWeight: FontWeight.w600,
                        color: _C.textPrimary,
                        letterSpacing: -0.2,
                      ),
                    ),
                    if (subtitle != null && subtitle!.isNotEmpty) ...[
                      const SizedBox(height: 2),
                      Text(
                        subtitle!,
                        style: const TextStyle(
                          fontSize: 12,
                          color: _C.textSub,
                        ),
                      ),
                    ],
                  ],
                ),
              ),
              const SizedBox(width: 8),
              if (isBusy)
                const SizedBox(
                  width: 18,
                  height: 18,
                  child: CircularProgressIndicator(
                      color: _C.accent, strokeWidth: 2),
                )
              else
                trailing ??
                    const Icon(Icons.chevron_right_rounded,
                        color: _C.textMuted, size: 18),
            ],
          ),
        ),
      ),
    );
  }
}

class _DistancePill extends StatelessWidget {
  const _DistancePill(this.label);
  final String label;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 3),
      decoration: BoxDecoration(
        color: _C.accent.withOpacity(0.1),
        borderRadius: BorderRadius.circular(999),
      ),
      child: Text(
        label,
        style: const TextStyle(
          fontSize: 10.5,
          fontWeight: FontWeight.w700,
          color: _C.accent,
        ),
      ),
    );
  }
}

class _SearchResultAvatarInitial extends StatelessWidget {
  const _SearchResultAvatarInitial(this.initial);
  final String initial;

  @override
  Widget build(BuildContext context) {
    return Center(
      child: Text(
        initial,
        style: const TextStyle(
          fontSize: 18,
          fontWeight: FontWeight.w700,
          color: _C.accent,
        ),
      ),
    );
  }
}
