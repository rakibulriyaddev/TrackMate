import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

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
  static const background = Color(0xFFF8F8F8);
  static const surface = Color(0xFFFFFFFF);
  static const divider = Color(0xFFEEEEEE);
  static const border = Color(0xFFE4E4E4);

  static const textPrimary = Color(0xFF111111);
  static const textTertiary = Color(0xFFBBBBBB);

  static const inactiveTab = Color(0xFFBBBBBB);

  static const iconDefault = Color(0xFF555555);
  static const iconSubtle = Color(0xFFAAAAAA);

  static const avatarBg = Color(0xFFEFEFEF);

  static const shadow = Color(0x08000000);
  static const onlineGreen = Color(0xFF4CAF50);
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

  static const tabLabel = TextStyle(
    fontFamily: 'Georgia',
    fontSize: 11,
    fontWeight: FontWeight.w500,
    letterSpacing: 1.0,
  );
}

// ─────────────────────────────────────────────
//  Avatar Widgets
// ─────────────────────────────────────────────
class _SingleAvatar extends StatelessWidget {
  const _SingleAvatar({required this.photoUrl});

  final String? photoUrl;

  @override
  Widget build(BuildContext context) {
    return Container(
      width: 34,
      height: 34,
      decoration: BoxDecoration(
        shape: BoxShape.circle,
        color: _AppColors.avatarBg,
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
        color: _AppColors.iconSubtle,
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
        color: _AppColors.avatarBg,
        border: Border.all(color: _AppColors.border, width: 1),
      ),
      child: const Center(
        child: Icon(
          Icons.group_rounded,
          size: 18,
          color: _AppColors.iconSubtle,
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
        padding: const EdgeInsets.only(right: 12),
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
                  Icons.tune_rounded,
                  size: 15,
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
  });

  final String title;
  final bool isGroup;
  final int memberCount;
  final String? photoUrl;

  @override
  Widget build(BuildContext context) {
    return Row(
      mainAxisSize: MainAxisSize.min,
      crossAxisAlignment: CrossAxisAlignment.center,
      children: [
        if (isGroup)
          const _GroupAvatar()
        else
          _SingleAvatar(photoUrl: photoUrl),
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
              const SizedBox(height: 2),
              if (isGroup)
                Text(
                  '$memberCount members',
                  style: _AppTypography.subtitleSmall,
                )
              else
                Text('DM', style: _AppTypography.subtitleSmall),
            ],
          ),
        ),
      ],
    );
  }
}

// ─────────────────────────────────────────────
//  Custom Tab Bar
// ─────────────────────────────────────────────
class _StyledTabBar extends StatefulWidget implements PreferredSizeWidget {
  const _StyledTabBar({required this.controller});

  final TabController controller;

  @override
  Size get preferredSize => const Size.fromHeight(50);

  @override
  State<_StyledTabBar> createState() => _StyledTabBarState();
}

class _StyledTabBarState extends State<_StyledTabBar> {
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
      height: 50,
      decoration: const BoxDecoration(
        color: _AppColors.surface,
        border: Border(
          bottom: BorderSide(color: _AppColors.divider, width: 1),
        ),
      ),
      padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 8),
      child: Row(
        children: [
          _TabPill(
            label: 'CHAT',
            icon: Icons.chat_bubble_outline_rounded,
            isActive: widget.controller.index == 0,
            onTap: () => widget.controller.animateTo(0),
          ),
          const SizedBox(width: 6),
          _TabPill(
            label: 'MAP',
            icon: Icons.map_outlined,
            isActive: widget.controller.index == 1,
            onTap: () => widget.controller.animateTo(1),
          ),
        ],
      ),
    );
  }
}

class _TabPill extends StatelessWidget {
  const _TabPill({
    required this.label,
    required this.icon,
    required this.isActive,
    required this.onTap,
  });

  final String label;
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
          padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 6),
          decoration: BoxDecoration(
            color: isActive ? _AppColors.textPrimary : Colors.transparent,
            borderRadius: BorderRadius.circular(20),
            border: isActive
                ? null
                : Border.all(color: _AppColors.border, width: 1),
          ),
          child: Row(
            mainAxisSize: MainAxisSize.min,
            children: [
              Icon(
                icon,
                size: 12,
                color: isActive ? Colors.white : _AppColors.inactiveTab,
              ),
              const SizedBox(width: 5),
              AnimatedDefaultTextStyle(
                duration: const Duration(milliseconds: 220),
                style: _AppTypography.tabLabel.copyWith(
                  color: isActive ? Colors.white : _AppColors.inactiveTab,
                ),
                child: Text(label),
              ),
            ],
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

  bool get _isGroup => widget.item?.isGroup ?? false;
  String get _groupId => widget.item?.groupId ?? '';

  @override
  void initState() {
    super.initState();
    _tabController = TabController(length: 2, vsync: this);
    _tabController.addListener(() => setState(() {}));

    SystemChrome.setSystemUIOverlayStyle(const SystemUiOverlayStyle(
      statusBarColor: Colors.transparent,
      statusBarIconBrightness: Brightness.dark,
      statusBarBrightness: Brightness.light,
    ));
  }

  @override
  void dispose() {
    _tabController.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final title = widget.item?.title ?? 'Conversation';

    // Only fetch group data when this is a group conversation.
    final groupAsync = _isGroup
        ? ref.watch(_groupProvider(_groupId))
        : const AsyncData<Group?>(null);

    final group = groupAsync.valueOrNull;
    final memberCount = group?.members.length ?? 0;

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
            photoUrl: null,
          ),
          titleSpacing: 0,
          actions: [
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
          bottom: _StyledTabBar(controller: _tabController),
          shadowColor: const Color(0x10000000),
          elevation: 0,
        ),
        body: TabBarView(
          controller: _tabController,
          physics: const ClampingScrollPhysics(),
          children: [
            ChatTab(
              conversationId: widget.conversationId,
              title: title,
              initialUnreadCount: widget.item?.unreadCount ?? 0,
              lastReadMessageOrder: widget.item?.lastReadMessageOrder ?? 0,
            ),
            MapTab(
              conversationId: widget.conversationId,
              group: group ??
                  Group(id: widget.conversationId, name: title),
              groupId: _groupId,
            ),
          ],
        ),
      ),
    );
  }
}
