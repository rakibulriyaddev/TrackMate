import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'package:trackmate/features/auth/presentation/providers/auth_provider.dart';
import 'package:trackmate/features/chat/data/chat_messages_provider.dart';
import 'package:trackmate/features/chat/domain/chat_message.dart';
import 'package:trackmate/features/home/data/social_data_provider.dart';

// ─────────────────────────────────────────────
//  Design Tokens  (mirrors conversation_screen.dart)
// ─────────────────────────────────────────────
class _C {
  static const background   = Color(0xFFF8F8F8);
  static const surface      = Color(0xFFFFFFFF);
  static const divider      = Color(0xFFEEEEEE);
  static const border       = Color(0xFFE4E4E4);

  static const textPrimary  = Color(0xFF111111);
  static const textSecondary= Color(0xFF666666);
  static const textTertiary = Color(0xFFBBBBBB);

  static const avatarBg     = Color(0xFFEFEFEF);
  static const iconSubtle   = Color(0xFFAAAAAA);

  // Bubbles
  static const myBubble     = Color(0xFF111111);
  static const myBubbleText = Color(0xFFFFFFFF);
  static const theirBubble  = Color(0xFFFFFFFF);
  static const theirBubbleText = Color(0xFF111111);

  // Input bar
  static const inputBg      = Color(0xFFF2F2F2);
  static const sendBtn      = Color(0xFF111111);

  static const shadow       = Color(0x08000000);
}

class _T {
  static const bubbleMy = TextStyle(
    fontSize: 14,
    height: 1.45,
    color: _C.myBubbleText,
    letterSpacing: 0.1,
  );

  static const bubbleTheir = TextStyle(
    fontSize: 14,
    height: 1.45,
    color: _C.theirBubbleText,
    letterSpacing: 0.1,
  );

  static const senderLabel = TextStyle(
    fontSize: 10,
    fontWeight: FontWeight.w500,
    color: _C.textTertiary,
    letterSpacing: 0.4,
  );

  static const timestampText = TextStyle(
    fontSize: 10,
    color: _C.textTertiary,
    letterSpacing: 0.1,
  );

  static const hintText = TextStyle(
    fontSize: 14,
    color: _C.textTertiary,
    letterSpacing: 0.1,
  );

  static const inputText = TextStyle(
    fontSize: 14,
    color: _C.textPrimary,
    letterSpacing: 0.1,
    height: 1.4,
  );

  static const errorText = TextStyle(
    fontSize: 13,
    color: Color(0xFF888888),
    letterSpacing: 0.1,
  );

  static const retryLabel = TextStyle(
    fontSize: 12,
    fontWeight: FontWeight.w500,
    color: _C.textPrimary,
    letterSpacing: 0.4,
    decoration: TextDecoration.underline,
  );
}

// ─────────────────────────────────────────────
//  ChatTab
// ─────────────────────────────────────────────
class ChatTab extends ConsumerStatefulWidget {
  const ChatTab({
    super.key,
    required this.conversationId,
    required this.title,
    this.senderAvatars = const {},
    this.initialUnreadCount = 0,
    this.lastReadMessageOrder = 0,
  });

  final String conversationId;
  final String title;
  final Map<String, String?> senderAvatars;
  final int initialUnreadCount;
  final int lastReadMessageOrder;

  @override
  ConsumerState<ChatTab> createState() => _ChatTabState();
}

class _ChatTabState extends ConsumerState<ChatTab> {
  final _messageController = TextEditingController();
  final _scrollController  = ScrollController();
  final Map<int, GlobalKey> _messageKeys = {};
  bool _sending = false;
  bool _didInitialScroll = false;
  bool _hasReachedBottom = false;
  Timer? _pollTimer;

  @override
  void initState() {
    super.initState();
    _scrollController.addListener(_onScroll);
    // Poll for new messages every 5 seconds.
    _pollTimer = Timer.periodic(
      const Duration(seconds: 5),
      (_) => ref.invalidate(messagesProvider(widget.conversationId)),
    );
  }

  @override
  void dispose() {
    _messageKeys.clear();
    _messageController.dispose();
    _scrollController.dispose();
    _pollTimer?.cancel();
    super.dispose();
  }

  // ── Scroll to bottom ───────────────────────────

  void _scrollToBottom({bool animated = true}) {
    if (!_scrollController.hasClients) return;
    final max = _scrollController.position.maxScrollExtent;
    if (animated) {
      _scrollController.animateTo(
        max,
        duration: const Duration(milliseconds: 220),
        curve: Curves.easeOut,
      );
    } else {
      _scrollController.jumpTo(max);
    }
  }

  // ── Scroll listener ────────────────────────────

  void _onScroll() {
    if (_hasReachedBottom) return;
    if (!_scrollController.hasClients) return;
    final pos = _scrollController.position;
    if (pos.pixels >= pos.maxScrollExtent - 40) {
      _hasReachedBottom = true;
      _markAsRead();
    }
  }

  // ── Mark as read ───────────────────────────────

  Future<void> _markAsRead() async {
    try {
      final client = ref.read(chatApiClientProvider);
      await client.markAsRead(widget.conversationId);
      ref.invalidate(conversationListProvider);
    } catch (_) {
      // Non-critical — ignore silently.
    }
  }

  // ── Send message ───────────────────────────────

  Future<void> _sendMessage() async {
    final text = _messageController.text.trim();
    if (text.isEmpty) return;
    final user = ref.read(authStateProvider).valueOrNull;
    if (user == null) return;

    setState(() => _sending = true);
    _messageController.clear();
    try {
      final client = ref.read(chatApiClientProvider);
      await client.sendMessage(
        conversationId: widget.conversationId,
        text: text,
      );
      ref.invalidate(messagesProvider(widget.conversationId));
      await Future<void>.delayed(const Duration(milliseconds: 100));
      if (mounted) _scrollToBottom();
    } catch (_) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(
            content: const Text(
              'Failed to send message',
              style: TextStyle(fontSize: 13, color: Colors.white),
            ),
            behavior: SnackBarBehavior.floating,
            backgroundColor: _C.textPrimary,
            shape: RoundedRectangleBorder(
              borderRadius: BorderRadius.circular(10),
            ),
            margin: const EdgeInsets.all(16),
          ),
        );
      }
    } finally {
      if (mounted) setState(() => _sending = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final currentUserId =
        ref.watch(authStateProvider).valueOrNull?.userId ?? '';
    final asyncMessages = ref.watch(messagesProvider(widget.conversationId));

    return ColoredBox(
      color: _C.background,
      child: Column(
        children: [
          // ── Message list ──────────────────────────────
          Expanded(
            child: asyncMessages.when(
              loading: () => const _LoadingState(),
              error: (_, __) => _ErrorState(
                onRetry: () => ref
                    .invalidate(messagesProvider(widget.conversationId)),
              ),
              data: (messages) {
                if (!_didInitialScroll && messages.isNotEmpty) {
                  _didInitialScroll = true;
                  final hasUnread = widget.initialUnreadCount > 0;

                  WidgetsBinding.instance.addPostFrameCallback((_) {
                    if (!hasUnread) {
                      _scrollToBottom(animated: false);
                      _hasReachedBottom = true;
                      _markAsRead();
                      return;
                    }

                    // Step A: jump to approximate position so the target item builds.
                    final firstUnreadIndex =
                        messages.length - widget.initialUnreadCount;
                    final maxExtent =
                        _scrollController.position.maxScrollExtent;
                    final approxOffset =
                        (firstUnreadIndex / messages.length) * maxExtent;
                    _scrollController
                        .jumpTo(approxOffset.clamp(0.0, maxExtent));

                    // Step B: after the target item renders, align it to the top.
                    WidgetsBinding.instance.addPostFrameCallback((_) {
                      final targetOrder = widget.lastReadMessageOrder + 1;
                      final key = _messageKeys[targetOrder];
                      if (key?.currentContext != null) {
                        Scrollable.ensureVisible(
                          key!.currentContext!,
                          alignment: 0.0,
                          duration: Duration.zero,
                        );
                      }
                    });
                  });
                }

                if (messages.isEmpty) return const _EmptyState();

                return RefreshIndicator(
                  onRefresh: () async =>
                      ref.invalidate(messagesProvider(widget.conversationId)),
                  color: _C.textPrimary,
                  child: ListView.builder(
                    controller: _scrollController,
                    padding: const EdgeInsets.fromLTRB(16, 20, 16, 12),
                    itemCount: messages.length,
                    itemBuilder: (context, i) {
                      final m = messages[i];
                      _messageKeys.putIfAbsent(m.order, () => GlobalKey());
                      final itemKey = _messageKeys[m.order]!;

                      final showTimestamp = i == 0 ||
                          !_sameDay(messages[i - 1].sentAt, m.sentAt);

                      if (m.isSystem) {
                        return KeyedSubtree(
                          key: itemKey,
                          child: Column(
                            children: [
                              if (showTimestamp)
                                _TimestampDivider(date: m.sentAt),
                              _SystemMessageRow(text: m.text ?? ''),
                            ],
                          ),
                        );
                      }

                      final isMe = m.senderId == currentUserId;
                      final isFirstInRun = i == 0 ||
                          messages[i - 1].senderId != m.senderId;
                      final isLastInRun = i == messages.length - 1 ||
                          messages[i + 1].senderId != m.senderId;

                      return KeyedSubtree(
                        key: itemKey,
                        child: Column(
                          children: [
                            if (showTimestamp)
                              _TimestampDivider(date: m.sentAt),
                            _MessageRow(
                              text: m.text ?? '',
                              senderId: m.senderId,
                              isMe: isMe,
                              showAvatar: isLastInRun,
                              showSenderLabel: !isMe && isFirstInRun,
                              photoUrl: isMe
                                  ? null
                                  : widget.senderAvatars[m.senderId],
                              myUserId: currentUserId,
                              isFirstInRun: isFirstInRun,
                              isLastInRun: isLastInRun,
                            ),
                          ],
                        ),
                      );
                    },
                  ),
                );
              },
            ),
          ),

          // ── Input bar ─────────────────────────────────
          _InputBar(
            controller: _messageController,
            sending: _sending,
            onSend: _sendMessage,
          ),
        ],
      ),
    );
  }

  bool _sameDay(DateTime? a, DateTime? b) {
    if (a == null || b == null) return false;
    return a.year == b.year && a.month == b.month && a.day == b.day;
  }
}

// ─────────────────────────────────────────────
//  Timestamp Divider
// ─────────────────────────────────────────────
class _TimestampDivider extends StatelessWidget {
  const _TimestampDivider({required this.date});
  final DateTime? date;

  String _label() {
    if (date == null) return '';
    final now = DateTime.now();
    final d = date!.toLocal();
    if (d.year == now.year && d.month == now.month && d.day == now.day) {
      return 'Today';
    }
    final yesterday = now.subtract(const Duration(days: 1));
    if (d.year == yesterday.year &&
        d.month == yesterday.month &&
        d.day == yesterday.day) {
      return 'Yesterday';
    }
    return '${d.day}/${d.month}/${d.year}';
  }

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 12),
      child: Row(
        children: [
          const Expanded(child: Divider(color: _C.divider, thickness: 1)),
          Padding(
            padding: const EdgeInsets.symmetric(horizontal: 10),
            child: Text(_label(), style: _T.timestampText),
          ),
          const Expanded(child: Divider(color: _C.divider, thickness: 1)),
        ],
      ),
    );
  }
}

// ─────────────────────────────────────────────
//  Input Bar
// ─────────────────────────────────────────────
class _InputBar extends StatefulWidget {
  const _InputBar({
    required this.controller,
    required this.sending,
    required this.onSend,
  });

  final TextEditingController controller;
  final bool sending;
  final VoidCallback onSend;

  @override
  State<_InputBar> createState() => _InputBarState();
}

class _InputBarState extends State<_InputBar> {
  bool _hasText = false;

  @override
  void initState() {
    super.initState();
    widget.controller.addListener(_onTextChange);
  }

  void _onTextChange() {
    final has = widget.controller.text.trim().isNotEmpty;
    if (has != _hasText) setState(() => _hasText = has);
  }

  @override
  void dispose() {
    widget.controller.removeListener(_onTextChange);
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.fromLTRB(16, 10, 16, 16),
      decoration: const BoxDecoration(
        color: _C.surface,
        border: Border(
          top: BorderSide(color: _C.divider, width: 1),
        ),
      ),
      child: SafeArea(
        top: false,
        child: Row(
          crossAxisAlignment: CrossAxisAlignment.end,
          children: [
            Expanded(
              child: Container(
                constraints: const BoxConstraints(maxHeight: 120),
                decoration: BoxDecoration(
                  color: _C.inputBg,
                  borderRadius: BorderRadius.circular(22),
                  border: Border.all(color: _C.border, width: 1),
                ),
                padding: const EdgeInsets.symmetric(
                  horizontal: 16,
                  vertical: 10,
                ),
                child: TextField(
                  controller: widget.controller,
                  style: _T.inputText,
                  decoration: const InputDecoration.collapsed(
                    hintText: 'Message…',
                    hintStyle: _T.hintText,
                  ),
                  maxLines: null,
                  textInputAction: TextInputAction.send,
                  onSubmitted: (_) => widget.onSend(),
                  cursorColor: _C.textPrimary,
                  cursorWidth: 1.5,
                ),
              ),
            ),
            const SizedBox(width: 10),
            AnimatedOpacity(
              opacity: _hasText ? 1.0 : 0.35,
              duration: const Duration(milliseconds: 180),
              child: MouseRegion(
                cursor: SystemMouseCursors.click,
                child: GestureDetector(
                  onTap: _hasText && !widget.sending ? widget.onSend : null,
                  child: AnimatedContainer(
                    duration: const Duration(milliseconds: 180),
                    width: 40,
                    height: 40,
                    decoration: BoxDecoration(
                      color: _hasText ? _C.sendBtn : _C.avatarBg,
                      borderRadius: BorderRadius.circular(20),
                    ),
                    child: widget.sending
                        ? const Center(
                            child: SizedBox(
                              width: 16,
                              height: 16,
                              child: CircularProgressIndicator(
                                strokeWidth: 1.5,
                                color: Colors.white,
                              ),
                            ),
                          )
                        : Icon(
                            Icons.arrow_upward_rounded,
                            size: 18,
                            color: _hasText
                                ? Colors.white
                                : _C.iconSubtle,
                          ),
                  ),
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}

// ─────────────────────────────────────────────
//  System Message Row
// ─────────────────────────────────────────────
class _SystemMessageRow extends StatelessWidget {
  const _SystemMessageRow({required this.text});
  final String text;

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 10, horizontal: 24),
      child: Center(
        child: Text(
          text,
          textAlign: TextAlign.center,
          style: const TextStyle(
            fontSize: 12,
            fontStyle: FontStyle.italic,
            color: _C.textTertiary,
            letterSpacing: 0.1,
            height: 1.4,
          ),
        ),
      ),
    );
  }
}

// ─────────────────────────────────────────────
//  Message Row
// ─────────────────────────────────────────────
class _MessageRow extends StatelessWidget {
  const _MessageRow({
    required this.text,
    required this.senderId,
    required this.isMe,
    required this.showAvatar,
    required this.showSenderLabel,
    required this.myUserId,
    required this.isFirstInRun,
    required this.isLastInRun,
    this.photoUrl,
  });

  final String text;
  final String senderId;
  final bool isMe;
  final bool showAvatar;
  final bool showSenderLabel;
  final String? photoUrl;
  final String myUserId;
  final bool isFirstInRun;
  final bool isLastInRun;

  @override
  Widget build(BuildContext context) {
    final topPad = isFirstInRun ? 10.0 : 2.0;

    if (isMe) {
      return Padding(
        padding: EdgeInsets.only(top: topPad),
        child: Row(
          mainAxisAlignment: MainAxisAlignment.end,
          crossAxisAlignment: CrossAxisAlignment.end,
          children: [
            Flexible(
              child: _Bubble(
                text: text,
                isMe: true,
                isFirstInRun: isFirstInRun,
                isLastInRun: isLastInRun,
              ),
            ),
            const SizedBox(width: 8),
            SizedBox(
              width: 28,
              child: showAvatar
                  ? const _Avatar(username: 'me', photoUrl: null)
                  : const SizedBox(),
            ),
          ],
        ),
      );
    }

    return Padding(
      padding: EdgeInsets.only(top: topPad),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          if (showSenderLabel)
            Padding(
              padding: const EdgeInsets.only(left: 40, bottom: 3),
              child: Text(senderId, style: _T.senderLabel),
            ),
          Row(
            mainAxisAlignment: MainAxisAlignment.start,
            crossAxisAlignment: CrossAxisAlignment.end,
            children: [
              SizedBox(
                width: 28,
                child: showAvatar
                    ? _Avatar(username: senderId, photoUrl: photoUrl)
                    : const SizedBox(),
              ),
              const SizedBox(width: 8),
              Flexible(
                child: _Bubble(
                  text: text,
                  isMe: false,
                  isFirstInRun: isFirstInRun,
                  isLastInRun: isLastInRun,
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
//  Bubble
// ─────────────────────────────────────────────
class _Bubble extends StatelessWidget {
  const _Bubble({
    required this.text,
    required this.isMe,
    required this.isFirstInRun,
    required this.isLastInRun,
  });

  final String text;
  final bool isMe;
  final bool isFirstInRun;
  final bool isLastInRun;

  BorderRadius get _radius {
    const r = Radius.circular(18);
    const rSmall = Radius.circular(5);

    if (isMe) {
      return BorderRadius.only(
        topLeft: r,
        topRight: r,
        bottomLeft: r,
        bottomRight: isLastInRun ? rSmall : r,
      );
    } else {
      return BorderRadius.only(
        topLeft: r,
        topRight: r,
        bottomLeft: isLastInRun ? rSmall : r,
        bottomRight: r,
      );
    }
  }

  @override
  Widget build(BuildContext context) {
    return Container(
      constraints: BoxConstraints(
        maxWidth: MediaQuery.of(context).size.width * 0.68,
      ),
      padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 9),
      decoration: BoxDecoration(
        color: isMe ? _C.myBubble : _C.theirBubble,
        borderRadius: _radius,
        border: isMe
            ? null
            : Border.all(color: _C.border, width: 1),
        boxShadow: isMe
            ? null
            : [
                BoxShadow(
                  color: _C.shadow,
                  blurRadius: 4,
                  offset: const Offset(0, 1),
                ),
              ],
      ),
      child: Text(
        text,
        style: isMe ? _T.bubbleMy : _T.bubbleTheir,
      ),
    );
  }
}

// ─────────────────────────────────────────────
//  Avatar
// ─────────────────────────────────────────────
class _Avatar extends StatelessWidget {
  const _Avatar({required this.username, this.photoUrl});

  final String username;
  final String? photoUrl;

  @override
  Widget build(BuildContext context) {
    return Container(
      width: 28,
      height: 28,
      decoration: BoxDecoration(
        shape: BoxShape.circle,
        color: _C.avatarBg,
        border: Border.all(color: _C.border, width: 1),
      ),
      child: photoUrl != null && photoUrl!.isNotEmpty
          ? ClipOval(
              child: Image.network(
                photoUrl!,
                fit: BoxFit.cover,
                errorBuilder: (_, __, ___) => _InitialFallback(username),
              ),
            )
          : _InitialFallback(username),
    );
  }
}

class _InitialFallback extends StatelessWidget {
  const _InitialFallback(this.username);
  final String username;

  @override
  Widget build(BuildContext context) {
    return Center(
      child: Text(
        username.isNotEmpty ? username[0].toUpperCase() : '?',
        style: const TextStyle(
          fontSize: 11,
          fontWeight: FontWeight.w600,
          color: _C.textSecondary,
          letterSpacing: -0.2,
        ),
      ),
    );
  }
}

// ─────────────────────────────────────────────
//  States
// ─────────────────────────────────────────────
class _LoadingState extends StatelessWidget {
  const _LoadingState();

  @override
  Widget build(BuildContext context) {
    return const Center(
      child: SizedBox(
        width: 20,
        height: 20,
        child: CircularProgressIndicator(
          strokeWidth: 1.5,
          color: Color(0xFFAAAAAA),
        ),
      ),
    );
  }
}

class _ErrorState extends StatelessWidget {
  const _ErrorState({required this.onRetry});
  final VoidCallback onRetry;

  @override
  Widget build(BuildContext context) {
    return Center(
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          const Icon(
            Icons.wifi_off_rounded,
            size: 32,
            color: _C.textTertiary,
          ),
          const SizedBox(height: 12),
          const Text('Could not load messages', style: _T.errorText),
          const SizedBox(height: 10),
          MouseRegion(
            cursor: SystemMouseCursors.click,
            child: GestureDetector(
              onTap: onRetry,
              child: const Text('Try again', style: _T.retryLabel),
            ),
          ),
        ],
      ),
    );
  }
}

class _EmptyState extends StatelessWidget {
  const _EmptyState();

  @override
  Widget build(BuildContext context) {
    return Center(
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          Container(
            width: 52,
            height: 52,
            decoration: const BoxDecoration(
              shape: BoxShape.circle,
              color: _C.avatarBg,
            ),
            child: const Icon(
              Icons.chat_bubble_outline_rounded,
              size: 24,
              color: _C.iconSubtle,
            ),
          ),
          const SizedBox(height: 14),
          const Text(
            'No messages yet',
            style: TextStyle(
              fontSize: 14,
              fontWeight: FontWeight.w500,
              color: _C.textSecondary,
              letterSpacing: 0.1,
            ),
          ),
          const SizedBox(height: 4),
          const Text(
            'Say hello 👋',
            style: TextStyle(
              fontSize: 12,
              color: _C.textTertiary,
            ),
          ),
        ],
      ),
    );
  }
}
