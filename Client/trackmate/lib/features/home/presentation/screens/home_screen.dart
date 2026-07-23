import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import 'dart:async';

import '../../../../core/providers/push_notification_provider.dart';
import '../../../../core/providers/signal_r_provider.dart';
import '../../../../core/services/location_status_service.dart';
import '../../../../core/services/location_upload_service.dart';
import '../../../../features/auth/auth_routes.dart';
import '../../../../features/auth/presentation/providers/auth_provider.dart';
import '../../data/social_data_provider.dart';
import '../../domain/models/conversation_item.dart';
import '../../home_routes.dart';
import '../widgets/notification_bar.dart';

// ─────────────────────────────────────────────
//  Design tokens
// ─────────────────────────────────────────────
class _AppColors {
  static const bg           = Color(0xFFF0F2F5);
  static const surface      = Color(0xFFFFFFFF);
  static const surface2     = Color(0xFFE8ECF2);
  static const border       = Color(0xFFD4DAE6);
  static const accent       = Color(0xFF2C4A8F);
  static const accentAmber  = Color(0xFF4A6080);
  static const textPrimary  = Color(0xFF0F1F3D);
  static const textSub      = Color(0xFF5A6A85);
  static const textMuted    = Color(0xFFAAB4C8);
  static const danger       = Color(0xFFC0392B);
  static const onlineGreen  = Color(0xFF4CAF50);
}

// ─────────────────────────────────────────────
//  HomeScreen
// ─────────────────────────────────────────────
class HomeScreen extends ConsumerStatefulWidget {
  const HomeScreen({super.key});

  @override
  ConsumerState<HomeScreen> createState() => _HomeScreenState();
}

class _HomeScreenState extends ConsumerState<HomeScreen>
    with SingleTickerProviderStateMixin {
  late final TabController _tabController;
  StreamSubscription<dynamic>? _signalRSub;

  @override
  void initState() {
    super.initState();
    _tabController = TabController(length: 2, vsync: this);
    // Start global location upload (30-sec, runs regardless of active screen).
    ref.read(locationUploadServiceProvider).start();
    // Connect SignalR hub and listen for incoming messages.
    ref.read(signalRConnectionProvider);
    _signalRSub = ref
        .read(signalRServiceProvider)
        .onNewMessage
        .listen((m) {
          ref.invalidate(conversationListProvider);
          // Ack live receipt so the sender's tick can flip to "delivered" —
          // this fires for every incoming message regardless of which
          // conversation screen (if any) is currently open.
          final myId = ref.read(authStateProvider).valueOrNull?.userId;
          if (myId != null && m.senderId != myId) {
            ref
                .read(signalRServiceProvider)
                .ackDelivered(m.conversationId, m.id, m.senderId);
          }
        });
    // Set up push-notification permission/listeners once, then keep the
    // FCM device token registered for as long as the user stays signed in.
    ref.read(pushNotificationServiceProvider).initialize();
    ref.read(pushRegistrationProvider);
  }

  @override
  void dispose() {
    _signalRSub?.cancel();
    _tabController.dispose();
    super.dispose();
  }

  void _openComposeSheet() {
    showModalBottomSheet<void>(
      context: context,
      backgroundColor: Colors.transparent,
      builder: (ctx) => _ComposeSheet(
        onNewMessage: () {
          Navigator.of(ctx).pop();
          context.push(HomeRoutes.addConversation);
        },
        onNewGroup: () {
          Navigator.of(ctx).pop();
          _openCreateGroupDialog();
        },
      ),
    );
  }

  void _openCreateGroupDialog() {
    final nameController = TextEditingController();
    showModalBottomSheet<void>(
      context: context,
      isScrollControlled: true,
      backgroundColor: Colors.transparent,
      builder: (ctx) => _CreateGroupSheet(
        nameController: nameController,
        onConfirm: () => _createGroup(ctx, nameController),
      ),
    );
  }

  Future<void> _createGroup(
      BuildContext context, TextEditingController nameController) async {
    final name = nameController.text.trim();
    if (name.isEmpty) return;
    if (!context.mounted) return;
    try {
      final client = ref.read(socialApiClientProvider);
      await client.createGroup(name: name);
      ref.invalidate(conversationListProvider);
      if (context.mounted) Navigator.of(context).pop();
    } catch (_) {
      if (context.mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(
            content: Text('Failed to create group'),
            behavior: SnackBarBehavior.floating,
          ),
        );
      }
    }
  }

  List<Conversation> _filterItems(List<Conversation> items,
      {bool unreadOnly = false}) {
    return unreadOnly ? items.where((c) => c.hasUnread).toList() : items;
  }

  @override
  Widget build(BuildContext context) {
    final asyncItems = ref.watch(conversationListProvider);

    return Scaffold(
      backgroundColor: _AppColors.bg,
      appBar: AppBar(
        backgroundColor: _AppColors.bg,
        surfaceTintColor: Colors.transparent,
        elevation: 0,
        titleSpacing: 20,
        title: Row(
          children: [
            Container(
              width: 34,
              height: 34,
              decoration: BoxDecoration(
                gradient: const LinearGradient(
                  colors: [Color(0xFF2C4A8F), Color(0xFF1A306B)],
                  begin: Alignment.topLeft,
                  end: Alignment.bottomRight,
                ),
                borderRadius: BorderRadius.circular(10),
                boxShadow: [
                  BoxShadow(
                    color: const Color(0xFF2C4A8F).withOpacity(0.3),
                    blurRadius: 10,
                    offset: const Offset(0, 3),
                  ),
                ],
              ),
              child: const Center(
                child: Text('📍', style: TextStyle(fontSize: 17)),
              ),
            ),
            const SizedBox(width: 10),
            const Text(
              'TrackMate',
              style: TextStyle(
                fontSize: 19,
                fontWeight: FontWeight.w700,
                letterSpacing: -0.5,
                color: _AppColors.textPrimary,
              ),
            ),
          ],
        ),
        actions: [
          const NotificationBell(),
          PopupMenuButton<String>(
            icon: const Icon(Icons.more_vert_rounded,
                color: _AppColors.textSub, size: 20),
            shape: RoundedRectangleBorder(
                borderRadius: BorderRadius.circular(12)),
            onSelected: (value) async {
              if (value == 'logout') {
                await ref.read(pushNotificationServiceProvider).unregisterForUser();
                await ref.read(authStateProvider.notifier).logout();
                if (context.mounted) context.go(AuthRoutes.login);
              }
            },
            itemBuilder: (ctx) => const [
              PopupMenuItem(
                value: 'logout',
                child: Row(
                  children: [
                    Icon(Icons.logout_rounded,
                        size: 18, color: _AppColors.danger),
                    SizedBox(width: 10),
                    Text('Logout'),
                  ],
                ),
              ),
            ],
          ),
          const SizedBox(width: 8),
        ],
        bottom: PreferredSize(
          preferredSize: const Size.fromHeight(1),
          child: Container(height: 1, color: _AppColors.border),
        ),
      ),
      body: Column(
        children: [
          ValueListenableBuilder<bool>(
            valueListenable: locationAvailableNotifier,
            builder: (_, available, __) =>
                available ? const SizedBox.shrink() : const _LocationOffBanner(),
          ),
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 12, 16, 4),
            child: _SegmentedTabBar(controller: _tabController),
          ),
          Expanded(
            child: asyncItems.when(
              loading: () => const Center(
                child: CircularProgressIndicator(
                  color: _AppColors.accent,
                  strokeWidth: 2,
                ),
              ),
              error: (err, _) => _ErrorState(
                onRetry: () => ref.invalidate(conversationListProvider),
              ),
              data: (items) => TabBarView(
                controller: _tabController,
                physics: const NeverScrollableScrollPhysics(),
                children: [
                  _ConversationList(
                    items: _filterItems(items),
                    onRefresh: () async =>
                        ref.invalidate(conversationListProvider),
                    onTap: (c) => context.push(
                      HomeRoutes.conversationPath(c.conversationId),
                      extra: c,
                    ),
                  ),
                  _ConversationList(
                    items: _filterItems(items, unreadOnly: true),
                    onRefresh: () async =>
                        ref.invalidate(conversationListProvider),
                    onTap: (c) => context.push(
                      HomeRoutes.conversationPath(c.conversationId),
                      extra: c,
                    ),
                  ),
                ],
              ),
            ),
          ),
        ],
      ),
      floatingActionButton: DecoratedBox(
        decoration: BoxDecoration(
          gradient: const LinearGradient(
            colors: [Color(0xFF2C4A8F), Color(0xFF1A306B)],
            begin: Alignment.topLeft,
            end: Alignment.bottomRight,
          ),
          borderRadius: BorderRadius.circular(16),
          boxShadow: [
            BoxShadow(
              color: const Color(0xFF2C4A8F).withOpacity(0.4),
              blurRadius: 16,
              offset: const Offset(0, 6),
            ),
          ],
        ),
        child: FloatingActionButton(
          onPressed: _openComposeSheet,
          backgroundColor: Colors.transparent,
          elevation: 0,
          shape: RoundedRectangleBorder(
              borderRadius: BorderRadius.circular(16)),
          child: const Icon(Icons.add_rounded, color: Colors.white, size: 26),
        ),
      ),
    );
  }
}

// ─────────────────────────────────────────────
//  Location-off banner — non-blocking, home only reminds; the map view is
//  where this actually becomes mandatory (see MapTab's hard gate).
// ─────────────────────────────────────────────
class _LocationOffBanner extends StatelessWidget {
  const _LocationOffBanner();

  @override
  Widget build(BuildContext context) {
    return Material(
      color: _AppColors.danger.withOpacity(0.1),
      child: InkWell(
        onTap: attemptEnableLocation,
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 10),
          child: Row(
            children: [
              const Icon(Icons.location_off_rounded,
                  size: 16, color: _AppColors.danger),
              const SizedBox(width: 8),
              const Expanded(
                child: Text(
                  "Location is off — others can't see you",
                  style: TextStyle(
                    fontSize: 12,
                    fontWeight: FontWeight.w500,
                    color: _AppColors.danger,
                  ),
                ),
              ),
              const Text(
                'Enable',
                style: TextStyle(
                  fontSize: 12,
                  fontWeight: FontWeight.w700,
                  color: _AppColors.danger,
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
//  Segmented Tab Bar
// ─────────────────────────────────────────────
class _SegmentedTabBar extends StatelessWidget {
  const _SegmentedTabBar({required this.controller});
  final TabController controller;

  static const _labels = ['All', 'Unread'];

  @override
  Widget build(BuildContext context) {
    return AnimatedBuilder(
      animation: controller,
      builder: (context, _) {
        return Row(
          children: [
            for (var i = 0; i < _labels.length; i++) ...[
              if (i > 0) const SizedBox(width: 8),
              Expanded(child: _chip(_labels[i], i)),
            ],
          ],
        );
      },
    );
  }

  Widget _chip(String label, int index) {
    final selected = controller.index == index;
    return GestureDetector(
      onTap: () => controller.animateTo(index),
      child: AnimatedContainer(
        duration: const Duration(milliseconds: 160),
        height: 34,
        alignment: Alignment.center,
        decoration: BoxDecoration(
          color: selected ? _AppColors.accent : _AppColors.surface,
          borderRadius: BorderRadius.circular(20),
          border: Border.all(
            color: selected ? _AppColors.accent : _AppColors.border,
          ),
        ),
        child: Text(
          label,
          style: TextStyle(
            fontSize: 12,
            fontWeight: FontWeight.w700,
            letterSpacing: 0.2,
            color: selected ? Colors.white : _AppColors.textSub,
          ),
        ),
      ),
    );
  }
}

// ─────────────────────────────────────────────
//  Conversation List
// ─────────────────────────────────────────────
class _ConversationList extends StatelessWidget {
  const _ConversationList({
    required this.items,
    required this.onTap,
    this.onRefresh,
  });
  final List<Conversation> items;
  final void Function(Conversation) onTap;
  final Future<void> Function()? onRefresh;

  @override
  Widget build(BuildContext context) {
    if (items.isEmpty) {
      return const Center(
        child: Text('Nothing here yet',
            style: TextStyle(color: _AppColors.textMuted, fontSize: 14)),
      );
    }
    return RefreshIndicator(
      onRefresh: onRefresh ?? () async {},
      color: _AppColors.accent,
      child: ListView.builder(
        padding: EdgeInsets.zero,
        itemCount: items.length,
        itemBuilder: (context, index) {
          final item = items[index];
          return _ConversationTile(
            conversation: item,
            onTap: () => onTap(item),
          );
        },
      ),
    );
  }
}

// ─────────────────────────────────────────────
//  Conversation Tile
// ─────────────────────────────────────────────
class _ConversationTile extends StatelessWidget {
  const _ConversationTile({required this.conversation, required this.onTap});
  final Conversation conversation;
  final VoidCallback onTap;

  static String _formatTime(DateTime dt) {
    final local = dt.toLocal();
    final h = local.hour.toString().padLeft(2, '0');
    final m = local.minute.toString().padLeft(2, '0');
    return '$h:$m';
  }

  @override
  Widget build(BuildContext context) {
    return InkWell(
      onTap: onTap,
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 2),
        child: Column(
          children: [
            Padding(
              padding: const EdgeInsets.symmetric(vertical: 11),
              child: Row(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  // Avatar
                  Stack(
                    clipBehavior: Clip.none,
                    children: [
                      Container(
                        width: 44,
                        height: 44,
                        decoration: BoxDecoration(
                          shape: BoxShape.circle,
                          color: _AppColors.accent.withOpacity(0.1),
                          border: Border.all(
                              color: _AppColors.accent.withOpacity(0.2)),
                        ),
                        child: conversation.photoUrl != null &&
                                conversation.photoUrl!.isNotEmpty
                            ? ClipOval(
                                child: Image.network(
                                  conversation.photoUrl!,
                                  fit: BoxFit.cover,
                                  width: 44,
                                  height: 44,
                                  errorBuilder: (_, __, ___) =>
                                      _ConversationAvatarInitial(conversation),
                                ),
                              )
                            : _ConversationAvatarInitial(conversation),
                      ),
                      // Active dot — DM peer's location pulled within the
                      // last minute. Groups and inactive peers get nothing.
                      if (!conversation.isGroup && conversation.isActive)
                        Positioned(
                          right: -1,
                          bottom: -1,
                          child: Container(
                            width: 12,
                            height: 12,
                            decoration: BoxDecoration(
                              shape: BoxShape.circle,
                              color: _AppColors.onlineGreen,
                              border: Border.all(
                                  color: _AppColors.surface, width: 2),
                            ),
                          ),
                        ),
                    ],
                  ),
                  const SizedBox(width: 12),
                  // Info
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          conversation.title,
                          style: TextStyle(
                            fontSize: 14,
                            fontWeight: conversation.hasUnread
                                ? FontWeight.w700
                                : FontWeight.w600,
                            color: _AppColors.textPrimary,
                            letterSpacing: -0.2,
                          ),
                        ),
                        if (conversation.lastMessagePreview != null) ...[
                          const SizedBox(height: 3),
                          Text(
                            conversation.lastMessagePreview!,
                            maxLines: 1,
                            overflow: TextOverflow.ellipsis,
                            style: TextStyle(
                              fontSize: 12,
                              color: conversation.hasUnread
                                  ? _AppColors.textSub
                                  : _AppColors.textMuted,
                              fontWeight: conversation.hasUnread
                                  ? FontWeight.w500
                                  : FontWeight.w400,
                            ),
                          ),
                        ],
                      ],
                    ),
                  ),
                  const SizedBox(width: 8),
                  // Time + unread badge
                  Column(
                    crossAxisAlignment: CrossAxisAlignment.end,
                    children: [
                      Text(
                        _formatTime(conversation.updatedAt),
                        style: const TextStyle(
                          fontSize: 10.5,
                          color: _AppColors.textMuted,
                        ),
                      ),
                      const SizedBox(height: 6),
                      if (conversation.hasUnread)
                        Container(
                          padding: const EdgeInsets.symmetric(
                              horizontal: 7, vertical: 3),
                          decoration: BoxDecoration(
                            color: _AppColors.danger,
                            borderRadius: BorderRadius.circular(10),
                          ),
                          child: Text(
                            '${conversation.unreadCount}',
                            style: const TextStyle(
                              fontSize: 11,
                              fontWeight: FontWeight.w700,
                              color: Colors.white,
                            ),
                          ),
                        )
                      else
                        const Icon(Icons.chevron_right_rounded,
                            color: _AppColors.textMuted, size: 16),
                    ],
                  ),
                ],
              ),
            ),
            Padding(
              padding: const EdgeInsets.only(left: 56),
              child: Container(height: 1, color: _AppColors.border),
            ),
          ],
        ),
      ),
    );
  }
}

class _ConversationAvatarInitial extends StatelessWidget {
  const _ConversationAvatarInitial(this.conversation);
  final Conversation conversation;

  @override
  Widget build(BuildContext context) {
    return Center(
      child: Text(
        conversation.avatarInitial,
        style: const TextStyle(
          fontSize: 17,
          fontWeight: FontWeight.w700,
          color: _AppColors.accent,
        ),
      ),
    );
  }
}

// ─────────────────────────────────────────────
//  Error state
// ─────────────────────────────────────────────
class _ErrorState extends StatelessWidget {
  const _ErrorState({required this.onRetry});
  final VoidCallback onRetry;

  @override
  Widget build(BuildContext context) {
    return Center(
      child: Column(
        mainAxisAlignment: MainAxisAlignment.center,
        children: [
          const Icon(Icons.wifi_off_rounded,
              color: _AppColors.textMuted, size: 40),
          const SizedBox(height: 12),
          const Text('Failed to load',
              style: TextStyle(
                  color: _AppColors.textSub,
                  fontSize: 14,
                  fontWeight: FontWeight.w500)),
          const SizedBox(height: 12),
          OutlinedButton(
            onPressed: onRetry,
            style: OutlinedButton.styleFrom(
              foregroundColor: _AppColors.accent,
              side: const BorderSide(color: _AppColors.accent, width: 1),
              shape: RoundedRectangleBorder(
                  borderRadius: BorderRadius.circular(10)),
              padding:
                  const EdgeInsets.symmetric(horizontal: 24, vertical: 10),
            ),
            child: const Text('Retry'),
          ),
        ],
      ),
    );
  }
}

// ─────────────────────────────────────────────
//  Create Group Bottom Sheet
// ─────────────────────────────────────────────
class _CreateGroupSheet extends StatelessWidget {
  const _CreateGroupSheet({
    required this.nameController,
    required this.onConfirm,
  });
  final TextEditingController nameController;
  final VoidCallback onConfirm;

  @override
  Widget build(BuildContext context) {
    return Container(
      decoration: const BoxDecoration(
        color: _AppColors.surface,
        borderRadius: BorderRadius.vertical(top: Radius.circular(24)),
        border: Border(top: BorderSide(color: _AppColors.border)),
      ),
      padding: EdgeInsets.only(
        left: 24,
        right: 24,
        top: 16,
        bottom: MediaQuery.of(context).viewInsets.bottom + 36,
      ),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Center(
            child: Container(
              width: 40,
              height: 4,
              decoration: BoxDecoration(
                color: _AppColors.border,
                borderRadius: BorderRadius.circular(2),
              ),
            ),
          ),
          const SizedBox(height: 20),
          const Text(
            'Create a group',
            style: TextStyle(
              fontSize: 18,
              fontWeight: FontWeight.w700,
              color: _AppColors.textPrimary,
              letterSpacing: -0.3,
            ),
          ),
          const SizedBox(height: 16),
          TextField(
            controller: nameController,
            autofocus: true,
            style: const TextStyle(color: _AppColors.textPrimary, fontSize: 14),
            onSubmitted: (_) => onConfirm(),
            decoration: InputDecoration(
              hintText: 'e.g. Weekend Hikers',
              hintStyle: const TextStyle(color: _AppColors.textMuted),
              filled: true,
              fillColor: _AppColors.surface2,
              contentPadding:
                  const EdgeInsets.symmetric(horizontal: 16, vertical: 14),
              enabledBorder: OutlineInputBorder(
                borderRadius: BorderRadius.circular(12),
                borderSide: const BorderSide(color: _AppColors.border),
              ),
              focusedBorder: OutlineInputBorder(
                borderRadius: BorderRadius.circular(12),
                borderSide: BorderSide(
                    color: _AppColors.accent.withOpacity(0.5), width: 1.5),
              ),
            ),
            cursorColor: _AppColors.accent,
          ),
          const SizedBox(height: 16),
          Row(
            children: [
              Expanded(
                child: OutlinedButton(
                  onPressed: () => Navigator.of(context).pop(),
                  style: OutlinedButton.styleFrom(
                    foregroundColor: _AppColors.textSub,
                    side: const BorderSide(color: _AppColors.border),
                    shape: RoundedRectangleBorder(
                        borderRadius: BorderRadius.circular(12)),
                    padding: const EdgeInsets.symmetric(vertical: 14),
                  ),
                  child: const Text('Cancel'),
                ),
              ),
              const SizedBox(width: 12),
              Expanded(
                flex: 2,
                child: DecoratedBox(
                  decoration: BoxDecoration(
                    gradient: const LinearGradient(
                      colors: [Color(0xFF2C4A8F), Color(0xFF1A306B)],
                    ),
                    borderRadius: BorderRadius.circular(12),
                    boxShadow: [
                      BoxShadow(
                        color: const Color(0xFF2C4A8F).withOpacity(0.35),
                        blurRadius: 12,
                        offset: const Offset(0, 4),
                      ),
                    ],
                  ),
                  child: ElevatedButton(
                    onPressed: onConfirm,
                    style: ElevatedButton.styleFrom(
                      backgroundColor: Colors.transparent,
                      shadowColor: Colors.transparent,
                      shape: RoundedRectangleBorder(
                          borderRadius: BorderRadius.circular(12)),
                      padding: const EdgeInsets.symmetric(vertical: 14),
                    ),
                    child: const Text(
                      'Create Group',
                      style: TextStyle(
                        fontWeight: FontWeight.w700,
                        color: Colors.white,
                      ),
                    ),
                  ),
                ),
              ),
            ],
          ),
        ],
      ),
    );
  }
}

// ─────────────────────────────────────────────
//  Compose bottom sheet — reached via the FAB
// ─────────────────────────────────────────────
class _ComposeSheet extends StatelessWidget {
  const _ComposeSheet({required this.onNewMessage, required this.onNewGroup});
  final VoidCallback onNewMessage;
  final VoidCallback onNewGroup;

  @override
  Widget build(BuildContext context) {
    return Container(
      decoration: const BoxDecoration(
        color: _AppColors.surface,
        borderRadius: BorderRadius.vertical(top: Radius.circular(24)),
        border: Border(top: BorderSide(color: _AppColors.border)),
      ),
      padding: EdgeInsets.only(
        left: 16,
        right: 16,
        top: 16,
        bottom: MediaQuery.of(context).viewInsets.bottom + 24,
      ),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          Container(
            width: 40,
            height: 4,
            decoration: BoxDecoration(
              color: _AppColors.border,
              borderRadius: BorderRadius.circular(2),
            ),
          ),
          const SizedBox(height: 12),
          _ComposeOption(
            icon: Icons.person_add_alt_1_outlined,
            label: 'New message',
            onTap: onNewMessage,
          ),
          _ComposeOption(
            icon: Icons.group_add_outlined,
            label: 'New group',
            onTap: onNewGroup,
          ),
        ],
      ),
    );
  }
}

class _ComposeOption extends StatelessWidget {
  const _ComposeOption({
    required this.icon,
    required this.label,
    required this.onTap,
  });
  final IconData icon;
  final String label;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    return InkWell(
      onTap: onTap,
      borderRadius: BorderRadius.circular(14),
      child: Padding(
        padding: const EdgeInsets.symmetric(vertical: 12, horizontal: 4),
        child: Row(
          children: [
            Container(
              width: 38,
              height: 38,
              decoration: BoxDecoration(
                color: _AppColors.accent.withOpacity(0.1),
                borderRadius: BorderRadius.circular(12),
              ),
              child: Icon(icon, size: 18, color: _AppColors.accent),
            ),
            const SizedBox(width: 14),
            Text(
              label,
              style: const TextStyle(
                fontSize: 14,
                fontWeight: FontWeight.w600,
                color: _AppColors.textPrimary,
              ),
            ),
          ],
        ),
      ),
    );
  }
}
