import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../../core/services/active_conversation_tracker.dart';
import '../../../../core/utils/geo_utils.dart';
import '../../../../features/auth/presentation/providers/auth_provider.dart';
import '../../../../features/home/data/social_data_provider.dart';
import '../../../../features/home/domain/models/conversation_item.dart';
import '../../../../features/home/domain/models/group.dart';
import '../../../../features/home/home_routes.dart';
import 'tabs/chat_tab.dart';
import 'tabs/map_tab.dart';

// ─────────────────────────────────────────────
//  Design Tokens
// ─────────────────────────────────────────────
class _AppColors {
  static const background = Color(0xFFF3F8EC);
  static const surface = Color(0xFFFFFFFF);
  static const border = Color(0xFFE3EFD3);

  static const textPrimary = Color(0xFF173404);
  static const textTertiary = Color(0xFF639922);

  static const inactiveTab = Color(0xFF639922);

  static const iconDefault = Color(0xFF3B6D11);

  /// Faint green chip background — toggle-pill track, group-avatar fallback.
  static const avatarBg = Color(0xFFEAF3DE);

  static const avatarGradientStart = Color(0xFF97C459);
  static const avatarGradientEnd = Color(0xFF639922);

  static const shadow = Color(0x14173404);
  static const onlineGreen = Color(0xFF4CAF50);
  static const offlineGray = Color(0xFFBDBDBD);
}

class _AppTypography {
  static const titleLarge = TextStyle(
    fontFamily: 'Georgia',
    fontSize: 17,
    fontWeight: FontWeight.w600,
    color: _AppColors.textPrimary,
    letterSpacing: -0.3,
    height: 1.2,
  );

  static const subtitleSmall = TextStyle(
    fontSize: 11,
    fontWeight: FontWeight.w400,
    color: _AppColors.textTertiary,
    letterSpacing: 0.2,
  );
}

// ─────────────────────────────────────────────
//  Avatar Widgets
// ─────────────────────────────────────────────
class _SingleAvatar extends StatelessWidget {
  const _SingleAvatar({required this.photoUrl, this.isActive});

  final String? photoUrl;

  /// DM peer's active state (location pulled within the last minute) —
  /// null hides the dot entirely (unknown yet / not applicable).
  final bool? isActive;

  @override
  Widget build(BuildContext context) {
    final avatar = Container(
      width: 34,
      height: 34,
      decoration: BoxDecoration(
        shape: BoxShape.circle,
        gradient: const LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: [_AppColors.avatarGradientStart, _AppColors.avatarGradientEnd],
        ),
        border: Border.all(color: _AppColors.border, width: 1),
      ),
      child: photoUrl != null
          ? ClipOval(
              child: Image.network(
                photoUrl!,
                fit: BoxFit.cover,
                errorBuilder: (_, __, ___) => const _PersonIcon(size: 34),
              ),
            )
          : const _PersonIcon(size: 34),
    );

    if (isActive == null) return avatar;

    return Stack(
      clipBehavior: Clip.none,
      children: [
        avatar,
        Positioned(
          right: -1,
          bottom: -1,
          child: Container(
            width: 11,
            height: 11,
            decoration: BoxDecoration(
              shape: BoxShape.circle,
              color: isActive! ? _AppColors.onlineGreen : _AppColors.offlineGray,
              border: Border.all(color: _AppColors.surface, width: 2),
            ),
          ),
        ),
      ],
    );
  }
}

class _PersonIcon extends StatelessWidget {
  const _PersonIcon({required this.size});
  final double size;

  @override
  Widget build(BuildContext context) {
    return Center(
      child: Icon(
        Icons.person_outline_rounded,
        size: size * 0.44,
        color: Colors.white,
      ),
    );
  }
}

class _GroupAvatar extends StatelessWidget {
  const _GroupAvatar();

  @override
  Widget build(BuildContext context) {
    return Container(
      width: 34,
      height: 34,
      decoration: BoxDecoration(
        shape: BoxShape.circle,
        gradient: const LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: [_AppColors.avatarGradientStart, _AppColors.avatarGradientEnd],
        ),
        border: Border.all(color: _AppColors.border, width: 1),
      ),
      child: const Center(
        child: Icon(
          Icons.group_rounded,
          size: 18,
          color: Colors.white,
        ),
      ),
    );
  }
}

// ─────────────────────────────────────────────
//  Back Button
// ─────────────────────────────────────────────
class _StyledBackButton extends StatelessWidget {
  const _StyledBackButton({required this.onPressed});
  final VoidCallback onPressed;

  @override
  Widget build(BuildContext context) {
    return Center(
      child: Padding(
        padding: const EdgeInsets.only(left: 12),
        child: MouseRegion(
          cursor: SystemMouseCursors.click,
          child: GestureDetector(
            onTap: onPressed,
            child: Container(
              width: 34,
              height: 34,
              decoration: BoxDecoration(
                color: _AppColors.surface,
                borderRadius: BorderRadius.circular(10),
                border: Border.all(color: _AppColors.border, width: 1),
                boxShadow: const [
                  BoxShadow(
                    color: _AppColors.shadow,
                    blurRadius: 6,
                    offset: Offset(0, 2),
                  ),
                ],
              ),
              child: const Center(
                child: Icon(
                  Icons.arrow_back_ios_new_rounded,
                  size: 14,
                  color: _AppColors.iconDefault,
                ),
              ),
            ),
          ),
        ),
      ),
    );
  }
}

// ─────────────────────────────────────────────
//  Settings Button
// ─────────────────────────────────────────────
class _StyledSettingsButton extends StatelessWidget {
  const _StyledSettingsButton({required this.onPressed});
  final VoidCallback onPressed;

  @override
  Widget build(BuildContext context) {
    return Center(
      child: Padding(
        padding: const EdgeInsets.only(right: 8),
        child: MouseRegion(
          cursor: SystemMouseCursors.click,
          child: GestureDetector(
            onTap: onPressed,
            child: const SizedBox(
              width: 34,
              height: 34,
              child: Center(
                child: Icon(
                  Icons.info_outline_rounded,
                  size: 24,
                  color: _AppColors.iconDefault,
                ),
              ),
            ),
          ),
        ),
      ),
    );
  }
}

// ─────────────────────────────────────────────
//  AppBar Title
// ─────────────────────────────────────────────
class _AppBarTitle extends StatelessWidget {
  const _AppBarTitle({
    required this.title,
    required this.isGroup,
    required this.memberCount,
    required this.photoUrl,
    this.dmDistanceLabel,
    this.dmIsActive,
  });

  final String title;
  final bool isGroup;
  final int memberCount;
  final String? photoUrl;

  /// "1.1 km away" / "250 m away" — null while unknown, or if the peer
  /// hasn't shared their location.
  final String? dmDistanceLabel;

  /// DM peer's active state (location pulled within the last minute).
  final bool? dmIsActive;

  @override
  Widget build(BuildContext context) {
    return Row(
      mainAxisSize: MainAxisSize.min,
      crossAxisAlignment: CrossAxisAlignment.center,
      children: [
        if (isGroup)
          const _GroupAvatar()
        else
          _SingleAvatar(photoUrl: photoUrl, isActive: dmIsActive),
        const SizedBox(width: 10),
        Flexible(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            mainAxisSize: MainAxisSize.min,
            children: [
              Text(
                title,
                style: _AppTypography.titleLarge,
                overflow: TextOverflow.ellipsis,
                maxLines: 1,
              ),
              if (isGroup) ...[
                const SizedBox(height: 2),
                Text(
                  memberCount == 1 ? '1 member' : '$memberCount members',
                  style: _AppTypography.subtitleSmall,
                ),
              ] else if (dmDistanceLabel != null) ...[
                const SizedBox(height: 2),
                Text(
                  dmDistanceLabel!,
                  style: _AppTypography.subtitleSmall,
                ),
              ],
            ],
          ),
        ),
      ],
    );
  }
}

// ─────────────────────────────────────────────
//  Inline Tab Toggle (CHAT / MAP)
// ─────────────────────────────────────────────
class _InlineTabToggle extends StatefulWidget {
  const _InlineTabToggle({required this.controller});

  final TabController controller;

  @override
  State<_InlineTabToggle> createState() => _InlineTabToggleState();
}

class _InlineTabToggleState extends State<_InlineTabToggle> {
  @override
  void initState() {
    super.initState();
    widget.controller.addListener(_rebuild);
  }

  void _rebuild() {
    if (mounted) setState(() {});
  }

  @override
  void dispose() {
    widget.controller.removeListener(_rebuild);
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.all(3),
      decoration: BoxDecoration(
        color: _AppColors.avatarBg,
        borderRadius: BorderRadius.circular(16),
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          _ToggleIcon(
            icon: Icons.chat_bubble_outline_rounded,
            isActive: widget.controller.index == 0,
            onTap: () => widget.controller.animateTo(0),
          ),
          const SizedBox(width: 4),
          _ToggleIcon(
            icon: Icons.map_outlined,
            isActive: widget.controller.index == 1,
            onTap: () => widget.controller.animateTo(1),
          ),
        ],
      ),
    );
  }
}

class _ToggleIcon extends StatelessWidget {
  const _ToggleIcon({
    required this.icon,
    required this.isActive,
    required this.onTap,
  });

  final IconData icon;
  final bool isActive;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    return MouseRegion(
      cursor: SystemMouseCursors.click,
      child: GestureDetector(
        behavior: HitTestBehavior.opaque,
        onTap: onTap,
        child: AnimatedContainer(
          duration: const Duration(milliseconds: 220),
          curve: Curves.easeOut,
          width: 32,
          height: 32,
          decoration: BoxDecoration(
            color: isActive ? _AppColors.textPrimary : Colors.transparent,
            shape: BoxShape.circle,
          ),
          child: Icon(
            icon,
            size: 16,
            color: isActive ? Colors.white : _AppColors.inactiveTab,
          ),
        ),
      ),
    );
  }
}

// ─────────────────────────────────────────────
//  Riverpod provider for a single group
// ─────────────────────────────────────────────
final _groupProvider =
    FutureProvider.autoDispose.family<Group?, String>((ref, groupId) async {
  if (groupId.isEmpty) return null;
  final client = ref.read(socialApiClientProvider);
  return client.getGroup(groupId);
});

// ─────────────────────────────────────────────
//  Conversation Screen
// ─────────────────────────────────────────────
class ConversationScreen extends ConsumerStatefulWidget {
  const ConversationScreen({
    super.key,
    required this.conversationId,
    this.item,
  });

  final String conversationId;
  final Conversation? item;

  @override
  ConsumerState<ConversationScreen> createState() => _ConversationScreenState();
}

class _ConversationScreenState extends ConsumerState<ConversationScreen>
    with SingleTickerProviderStateMixin {
  late TabController _tabController;

  /// Prefers the live `conversationListProvider` entry (kept fresh by every
  /// NewMessage/MessagesRead/MessageDelivered event) over the `widget.item`
  /// snapshot passed at navigation time — otherwise fields like
  /// `peerLastReadMessageOrder` would stay frozen at their nav-time value
  /// for the rest of this screen's lifetime, since `widget.item` never
  /// updates on its own. Falls back to `widget.item` only when the list
  /// isn't loaded yet or doesn't have this conversation (e.g. brand new,
  /// or notification-tap navigation with only the conversation ID).
  Conversation? get _resolvedItem {
    final list = ref.watch(conversationListProvider).valueOrNull;
    if (list != null) {
      for (final c in list) {
        if (c.conversationId == widget.conversationId) return c;
      }
    }
    return widget.item;
  }

  bool get _isGroup => _resolvedItem?.isGroup ?? false;
  String get _groupId => _resolvedItem?.groupId ?? '';
  String get _title => _resolvedItem?.title ?? 'Conversation';

  // ── DM location — single poll shared by the app-bar distance subtitle
  // and MapTab (MapTab no longer polls GetDmLocation itself, so this is
  // the only place that hits that endpoint for a DM conversation).
  String? _dmDistanceLabel;
  Group? _dmGroup;
  GroupMember? _dmPeer;
  Timer? _dmLocationTimer;

  @override
  void initState() {
    super.initState();
    _tabController = TabController(length: 2, vsync: this);
    _tabController.addListener(() => setState(() {}));

    // Lets PushNotificationService suppress a redundant local notification
    // while this exact conversation is on-screen.
    ActiveConversationTracker.current = widget.conversationId;

    SystemChrome.setSystemUIOverlayStyle(const SystemUiOverlayStyle(
      statusBarColor: Colors.transparent,
      statusBarIconBrightness: Brightness.dark,
      statusBarBrightness: Brightness.light,
    ));

    if (!_isGroup) {
      _fetchDmLocation();
      _dmLocationTimer =
          Timer.periodic(const Duration(seconds: 30), (_) => _fetchDmLocation());
    }
  }

  Future<void> _fetchDmLocation() async {
    try {
      final client = ref.read(socialApiClientProvider);
      final members = await client.getDmLocation(widget.conversationId);
      final myUserId = ref.read(authStateProvider).valueOrNull?.userId;

      GroupMember? me, peer;
      for (final m in members) {
        if (m.userId == myUserId) {
          me = m;
        } else {
          peer = m;
        }
      }

      final label = (me?.hasLocation == true && peer?.hasLocation == true)
          ? GeoUtils.formatDistanceStatus(
              GeoUtils.haversineMeters(me!.location!.latLng, peer!.location!.latLng),
              isActive: peer.isActive,
              updatedAt: peer.location!.updatedAt,
            )
          : null;
      if (mounted) {
        setState(() {
          _dmDistanceLabel = label;
          _dmGroup = Group(id: widget.conversationId, name: _title, members: members);
          _dmPeer = peer;
        });
      }
    } catch (_) {
      // Secondary UI detail — keep the last known label/group on failure.
    }
  }

  @override
  void dispose() {
    if (ActiveConversationTracker.current == widget.conversationId) {
      ActiveConversationTracker.current = null;
    }
    _dmLocationTimer?.cancel();
    _tabController.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final item = _resolvedItem;
    final title = _title;

    // Only fetch group data when this is a group conversation.
    final groupAsync = _isGroup
        ? ref.watch(_groupProvider(_groupId))
        : const AsyncData<Group?>(null);

    final group = groupAsync.valueOrNull;
    final memberCount = group?.members.length ?? 0;
    final myPhotoUrl = ref.watch(myProfileProvider).valueOrNull?.photoUrl;

    return Theme(
      data: Theme.of(context).copyWith(
        scaffoldBackgroundColor: _AppColors.background,
        appBarTheme: const AppBarTheme(
          backgroundColor: _AppColors.surface,
          surfaceTintColor: Colors.transparent,
          elevation: 0,
          scrolledUnderElevation: 0,
        ),
      ),
      child: Scaffold(
        backgroundColor: _AppColors.background,
        appBar: AppBar(
          toolbarHeight: 62,
          automaticallyImplyLeading: false,
          systemOverlayStyle: const SystemUiOverlayStyle(
            statusBarBrightness: Brightness.light,
            statusBarIconBrightness: Brightness.dark,
          ),
          leading: _StyledBackButton(
            onPressed: () => context.go(HomeRoutes.home),
          ),
          title: _AppBarTitle(
            title: title,
            isGroup: _isGroup,
            memberCount: memberCount,
            photoUrl: _isGroup ? null : item?.photoUrl,
            dmDistanceLabel: _isGroup ? null : _dmDistanceLabel,
            dmIsActive: _isGroup ? null : _dmPeer?.isActive,
          ),
          titleSpacing: 0,
          actions: [
            _InlineTabToggle(controller: _tabController),
            const SizedBox(width: 6),
            if (_isGroup)
              _StyledSettingsButton(
                onPressed: () => context.push(
                  '/group/${widget.conversationId}/manage',
                  extra: title,
                ),
              )
            else
              const SizedBox(width: 12),
          ],
          shadowColor: const Color(0x10000000),
          elevation: 0,
        ),
        body: TabBarView(
          controller: _tabController,
          physics: const NeverScrollableScrollPhysics(),
          children: [
            ChatTab(
              conversationId: widget.conversationId,
              title: title,
              senderAvatars: {
                for (final m in group?.members ?? const <GroupMember>[])
                  m.userId: m.photoUrl,
              },
              dmPhotoUrl: _isGroup ? null : item?.photoUrl,
              myPhotoUrl: myPhotoUrl,
              initialUnreadCount: item?.unreadCount ?? 0,
              lastReadMessageOrder: item?.lastReadMessageOrder ?? 0,
              peerLastReadMessageOrder: item?.peerLastReadMessageOrder,
              isGroup: _isGroup,
            ),
            MapTab(
              conversationId: widget.conversationId,
              group: _isGroup
                  ? (group ?? Group(id: widget.conversationId, name: title))
                  : (_dmGroup ?? Group(id: widget.conversationId, name: title)),
              groupId: _groupId,
              isGroup: _isGroup,
            ),
          ],
        ),
      ),
    );
  }
}
