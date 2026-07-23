import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../../core/providers/push_notification_provider.dart';
import '../../../../core/services/push_notification_service.dart';
import '../../home_routes.dart';

// ─────────────────────────────────────────────
//  Design tokens (mirrors home_screen.dart's palette)
// ─────────────────────────────────────────────
class _C {
  static const surface = Color(0xFFFFFFFF);
  static const border = Color(0xFFD4DAE6);
  static const accent = Color(0xFF2C4A8F);
  static const textPrimary = Color(0xFF0F1F3D);
  static const textSub = Color(0xFF5A6A85);
  static const textMuted = Color(0xFFAAB4C8);
  static const danger = Color(0xFFC0392B);
}

/// Bell icon for the home app bar — shows a badge with the pending-push
/// count and opens a lightweight in-app notification center on tap. This is
/// the "notification bar" required alongside real OS push notifications:
/// a minimal list of pending/undismissed pushes with per-item dismiss and a
/// manual "clear all".
class NotificationBell extends ConsumerWidget {
  const NotificationBell({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final count = ref.watch(notificationBarProvider).length;

    return Stack(
      clipBehavior: Clip.none,
      children: [
        IconButton(
          icon: const Icon(Icons.notifications_outlined,
              color: _C.textSub, size: 22),
          onPressed: () => _openNotificationBar(context),
        ),
        if (count > 0)
          Positioned(
            right: 6,
            top: 6,
            child: Container(
              padding: const EdgeInsets.symmetric(horizontal: 5, vertical: 1),
              constraints: const BoxConstraints(minWidth: 16),
              decoration: BoxDecoration(
                color: _C.danger,
                borderRadius: BorderRadius.circular(8),
              ),
              child: Text(
                count > 9 ? '9+' : '$count',
                textAlign: TextAlign.center,
                style: const TextStyle(
                  fontSize: 10,
                  fontWeight: FontWeight.w700,
                  color: Colors.white,
                ),
              ),
            ),
          ),
      ],
    );
  }

  void _openNotificationBar(BuildContext context) {
    showModalBottomSheet<void>(
      context: context,
      backgroundColor: Colors.transparent,
      isScrollControlled: true,
      builder: (_) => const _NotificationBarSheet(),
    );
  }
}

class _NotificationBarSheet extends ConsumerWidget {
  const _NotificationBarSheet();

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final items = ref.watch(notificationBarProvider);

    return Container(
      constraints: BoxConstraints(
        maxHeight: MediaQuery.of(context).size.height * 0.7,
      ),
      decoration: const BoxDecoration(
        color: _C.surface,
        borderRadius: BorderRadius.vertical(top: Radius.circular(24)),
        border: Border(top: BorderSide(color: _C.border)),
      ),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          const SizedBox(height: 12),
          Container(
            width: 40,
            height: 4,
            decoration: BoxDecoration(
              color: _C.border,
              borderRadius: BorderRadius.circular(2),
            ),
          ),
          Padding(
            padding: const EdgeInsets.fromLTRB(20, 16, 12, 8),
            child: Row(
              children: [
                const Expanded(
                  child: Text(
                    'Notifications',
                    style: TextStyle(
                      fontSize: 16,
                      fontWeight: FontWeight.w700,
                      color: _C.textPrimary,
                      letterSpacing: -0.2,
                    ),
                  ),
                ),
                if (items.isNotEmpty)
                  TextButton(
                    onPressed: () {
                      ref.read(pushNotificationServiceProvider).clearAll();
                      Navigator.of(context).pop();
                    },
                    child: const Text(
                      'Clear all',
                      style: TextStyle(
                        fontSize: 13,
                        fontWeight: FontWeight.w600,
                        color: _C.accent,
                      ),
                    ),
                  ),
              ],
            ),
          ),
          if (items.isEmpty)
            const Padding(
              padding: EdgeInsets.only(bottom: 40, top: 12),
              child: Text(
                'No notifications',
                style: TextStyle(color: _C.textMuted, fontSize: 13),
              ),
            )
          else
            Flexible(
              child: ListView.separated(
                shrinkWrap: true,
                padding: const EdgeInsets.only(bottom: 16),
                itemCount: items.length,
                separatorBuilder: (_, __) =>
                    const Divider(height: 1, color: _C.border),
                itemBuilder: (context, i) =>
                    _NotificationTile(item: items[i]),
              ),
            ),
        ],
      ),
    );
  }
}

class _NotificationTile extends ConsumerWidget {
  const _NotificationTile({required this.item});
  final PendingNotification item;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    return ListTile(
      title: Text(
        item.title,
        maxLines: 1,
        overflow: TextOverflow.ellipsis,
        style: const TextStyle(
          fontSize: 14,
          fontWeight: FontWeight.w600,
          color: _C.textPrimary,
        ),
      ),
      subtitle: Text(
        item.preview,
        maxLines: 1,
        overflow: TextOverflow.ellipsis,
        style: const TextStyle(fontSize: 12, color: _C.textSub),
      ),
      trailing: IconButton(
        icon: const Icon(Icons.close_rounded, size: 18, color: _C.textMuted),
        onPressed: () => ref
            .read(pushNotificationServiceProvider)
            .dismiss(item.conversationId),
      ),
      onTap: () {
        // Tapping a specific item still clears the whole tray, matching
        // tap-from-system-notification behavior.
        ref.read(pushNotificationServiceProvider).clearAll();
        Navigator.of(context).pop();
        context.go(HomeRoutes.conversationPath(item.conversationId));
      },
    );
  }
}
