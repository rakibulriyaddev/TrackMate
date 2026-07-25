import 'dart:async';

import 'package:dio/dio.dart';
import 'package:emoji_picker_flutter/emoji_picker_flutter.dart';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'package:trackmate/core/providers/signal_r_provider.dart';
import 'package:trackmate/core/services/signal_r_service.dart';
import 'package:trackmate/features/auth/presentation/providers/auth_provider.dart';
import 'package:trackmate/features/chat/data/chat_messages_provider.dart';
import 'package:trackmate/features/chat/data/chat_outbox_service.dart';
import 'package:trackmate/features/chat/domain/chat_message.dart';
import 'package:trackmate/features/home/data/social_data_provider.dart';

/// Outgoing-message delivery state, derived client-side — never persisted
/// per-message. [seen] is a watermark comparison against the peer's own read
/// cursor; [delivered] is populated live from an ephemeral SignalR ack.
enum _MsgStatus { pending, sent, delivered, seen }

_MsgStatus _statusFor(
  ChatMessage message,
  int? peerLastReadMessageOrder,
  Set<String> deliveredMessageIds,
) {
  // Still sitting in the offline outbox — hasn't reached the server, so it
  // can't be sent/delivered/seen yet. Checked first: an outbox placeholder's
  // `order` is meaningless for the seen-watermark comparison below.
  if (message.isPending) return _MsgStatus.pending;
  if (peerLastReadMessageOrder != null &&
      message.order <= peerLastReadMessageOrder) {
    return _MsgStatus.seen;
  }
  // Live ack (this session) or a server-persisted ack picked up by a
  // fetch/reconnect refetch — either is enough to show "delivered".
  if (deliveredMessageIds.contains(message.id) ||
      message.deliveredTo.isNotEmpty) {
    return _MsgStatus.delivered;
  }
  return _MsgStatus.sent;
}

// ─────────────────────────────────────────────
//  Design Tokens  (mirrors conversation_screen.dart)
// ─────────────────────────────────────────────
class _C {
  static const background   = Color(0xFFF3F8EC);
  static const surface      = Color(0xFFFFFFFF);
  static const divider      = Color(0xFFE3EFD3);
  static const border       = Color(0xFFE3EFD3);

  static const textPrimary  = Color(0xFF173404);
  static const textSecondary= Color(0xFF3B6D11);
  static const textTertiary = Color(0xFF639922);

  /// Faint green chip background — disabled send-button fill only.
  static const avatarBg     = Color(0xFFEAF3DE);
  static const avatarGradientStart = Color(0xFF97C459);
  static const avatarGradientEnd   = Color(0xFF639922);
  static const iconSubtle   = Color(0xFF639922);
  static const seenTick     = Color(0xFF3897F0);

  // Bubbles
  static const bubbleGradientStart = Color(0xFF97C459);
  static const bubbleGradientEnd   = Color(0xFF639922);
  static const myBubbleText = Color(0xFFFFFFFF);
  static const theirBubble  = Color(0xFFFFFFFF);
  static const theirBubbleText = Color(0xFF173404);

  // Input bar
  static const inputBg      = Color(0xFFFFFFFF);
  static const sendBtn      = Color(0xFF3B6D11);

  static const shadow       = Color(0x14173404);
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
    this.dmPhotoUrl,
    this.myPhotoUrl,
    this.initialUnreadCount = 0,
    this.lastReadMessageOrder = 0,
    this.peerLastReadMessageOrder,
    this.isGroup = false,
  });

  final String conversationId;
  final String title;
  final Map<String, String?> senderAvatars;

  /// Fallback avatar for 1:1 DMs, where the peer's userId isn't known up
  /// front — used whenever [senderAvatars] has no entry for the sender.
  final String? dmPhotoUrl;

  /// The caller's own avatar, shown next to their own messages.
  final String? myPhotoUrl;
  final int initialUnreadCount;
  final int lastReadMessageOrder;

  /// DM peer's read cursor, used to derive "seen" ticks on my own messages.
  /// Null for groups — group messages never show delivered/seen, sent-only.
  final int? peerLastReadMessageOrder;

  /// Groups only ever show a sent tick — no per-member delivered/seen,
  /// since a MarkAsRead from any one member isn't "everyone saw it".
  final bool isGroup;

  @override
  ConsumerState<ChatTab> createState() => _ChatTabState();
}

class _ChatTabState extends ConsumerState<ChatTab> with WidgetsBindingObserver {
  final _messageController = TextEditingController();
  final _scrollController  = ScrollController();
  final _textFieldFocusNode = FocusNode();
  final Map<int, GlobalKey> _messageKeys = {};
  bool _sending = false;
  bool _didInitialScroll = false;
  bool _showEmojiPicker = false;
  double _lastBottomInset = 0;
  StreamSubscription<ChatMessage>? _signalRSub;
  StreamSubscription<MessagesReadEvent>? _messagesReadSub;
  StreamSubscription<MessageDeliveredEvent>? _messageDeliveredSub;
  StreamSubscription<void>? _reconnectedSub;

  int? _peerLastReadMessageOrder;
  final Set<String> _deliveredMessageIds = {};
  bool _loadingOlder = false;

  /// The one message (mine) whose tick is currently tapped into view —
  /// null means "show the default tick only" (last message, if it's mine).
  String? _revealedMessageId;

  /// The message the user swiped on, pending send as a reply — null means
  /// no reply in progress, shown as a preview bar above the input.
  ChatMessage? _replyTarget;

  @override
  void initState() {
    super.initState();
    // Tapping into the field while the emoji panel is open hands control
    // back to the system keyboard, mirroring WhatsApp/Messenger.
    _textFieldFocusNode.addListener(() {
      if (_textFieldFocusNode.hasFocus && _showEmojiPicker) {
        setState(() => _showEmojiPicker = false);
      }
    });
    WidgetsBinding.instance.addObserver(this);
    _scrollController.addListener(_onScroll);
    _peerLastReadMessageOrder = widget.peerLastReadMessageOrder;
    // Subscribe to real-time messages for this conversation via SignalR.
    final signalR = ref.read(signalRServiceProvider);
    _signalRSub = signalR.onNewMessage
        .where((m) => m.conversationId == widget.conversationId)
        .listen((m) {
          ref
              .read(messagesProvider(widget.conversationId).notifier)
              .append(m);
        });
    // Groups stay sent-only — one member's read position isn't "seen by
    // everyone", so live seen/delivered updates are only wired for DMs.
    if (!widget.isGroup) {
      _messagesReadSub = signalR.onMessagesRead
          .where((e) => e.conversationId == widget.conversationId)
          .listen((e) {
            // Only the peer's read position matters — my own MarkAsRead
            // calls broadcast too, but they don't move my own ticks.
            final myUserId = ref.read(authStateProvider).valueOrNull?.userId;
            if (e.userId == myUserId) return;
            setState(() => _peerLastReadMessageOrder = e.lastReadMessageOrder);
          });
      _messageDeliveredSub = signalR.onMessageDelivered
          .where((e) => e.conversationId == widget.conversationId)
          .listen((e) {
            setState(() => _deliveredMessageIds.add(e.messageId));
          });
    }
    // A dropped connection can lose delivered/read events broadcast while
    // we were offline (they're not queued server-side for replay) — refetch
    // on reconnect so stuck ticks catch back up from persisted state.
    _reconnectedSub = signalR.onReconnected.listen((_) {
      ref.invalidate(messagesProvider(widget.conversationId));
      ref.invalidate(conversationListProvider);
    });
  }

  @override
  void didUpdateWidget(covariant ChatTab oldWidget) {
    super.didUpdateWidget(oldWidget);
    // Parent re-passes a fresher peerLastReadMessageOrder snapshot whenever
    // conversationListProvider refreshes (e.g. after the reconnect refetch
    // above) — only move it forward, never regress behind a live event.
    final newOrder = widget.peerLastReadMessageOrder;
    if (newOrder != null &&
        (_peerLastReadMessageOrder == null ||
            newOrder > _peerLastReadMessageOrder!)) {
      setState(() => _peerLastReadMessageOrder = newOrder);
    }
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    _signalRSub?.cancel();
    _messagesReadSub?.cancel();
    _messageDeliveredSub?.cancel();
    _reconnectedSub?.cancel();
    _messageKeys.clear();
    _messageController.dispose();
    _scrollController.dispose();
    _textFieldFocusNode.dispose();
    super.dispose();
  }

  // ── Emoji picker ────────────────────────────────

  void _toggleEmojiPicker() {
    if (_showEmojiPicker) {
      setState(() => _showEmojiPicker = false);
      _textFieldFocusNode.requestFocus();
    } else {
      _textFieldFocusNode.unfocus();
      setState(() => _showEmojiPicker = true);
    }
  }

  void _insertEmoji(Emoji emoji) {
    final text = _messageController.text;
    final selection = _messageController.selection;
    final start = selection.start >= 0 ? selection.start : text.length;
    final end = selection.end >= 0 ? selection.end : text.length;
    final newText = text.replaceRange(start, end, emoji.emoji);
    final cursor = start + emoji.emoji.length;
    _messageController.value = TextEditingValue(
      text: newText,
      selection: TextSelection.collapsed(offset: cursor),
    );
  }

  // ── Keyboard show/hide ──────────────────────────
  // Fires whenever the OS-reported view insets change (keyboard animating
  // in/out). Bottom inset is the live keyboard height for the current
  // device/font-scale, so this scrolls correctly regardless of screen size.
  @override
  void didChangeMetrics() {
    final view = WidgetsBinding.instance.platformDispatcher.views.first;
    final bottomInset = view.viewInsets.bottom / view.devicePixelRatio;
    final wasCovered = _lastBottomInset;
    _lastBottomInset = bottomInset;
    if (bottomInset > wasCovered) {
      // Keyboard opening — wait for the resize/animation to settle, then
      // reveal the latest message above the input bar.
      WidgetsBinding.instance.addPostFrameCallback((_) {
        if (mounted) _scrollToBottom();
      });
    }
  }

  // ── Load older messages (scroll-up pagination) ─
  // Reversed list: the top edge (oldest messages) is maxScrollExtent, not 0.
  // Fire the older-page fetch a bit before the user actually hits it so the
  // fetch has time to land before they see blank space.
  void _onScroll() {
    if (!_scrollController.hasClients || _loadingOlder) return;
    final position = _scrollController.position;
    if (position.pixels < position.maxScrollExtent - 400) return;

    final notifier = ref.read(messagesProvider(widget.conversationId).notifier);
    if (!notifier.hasMore) return;

    _loadingOlder = true;
    notifier.loadMore().whenComplete(() {
      if (mounted) _loadingOlder = false;
    });
  }

  // ── Scroll to bottom ───────────────────────────
  // The list is rendered with `reverse: true`, so scroll offset 0 IS the
  // bottom (newest message) exactly, regardless of how many items
  // ListView.builder has lazily built further up — no estimate, no retry.

  void _scrollToBottom({bool animated = true}) {
    if (!_scrollController.hasClients) return;
    if (animated) {
      _scrollController.animateTo(
        0,
        duration: const Duration(milliseconds: 220),
        curve: Curves.easeOut,
      );
    } else {
      _scrollController.jumpTo(0);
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

  // ── Tick reveal (tap to show status, at most one at a time) ──

  void _toggleTicks(String messageId) {
    setState(() {
      _revealedMessageId = _revealedMessageId == messageId ? null : messageId;
    });
  }

  // ── Reply (swipe on a message row) ─────────────

  void _setReplyTarget(ChatMessage message) {
    setState(() => _replyTarget = message);
    _textFieldFocusNode.requestFocus();
    // requestFocus() alone doesn't reliably raise the IME when called from a
    // drag gesture (vs. a direct tap on the TextField) — force it explicitly.
    SystemChannels.textInput.invokeMethod('TextInput.show');
  }

  void _cancelReply() => setState(() => _replyTarget = null);

  // ── Send message ───────────────────────────────

  Future<void> _sendMessage() async {
    final text = _messageController.text.trim();
    if (text.isEmpty) return;
    final user = ref.read(authStateProvider).valueOrNull;
    if (user == null) return;

    final replyToMessageId = _replyTarget?.id;
    setState(() {
      _sending = true;
      _replyTarget = null;
    });
    _messageController.clear();
    try {
      final client = ref.read(chatApiClientProvider);
      await client.sendMessage(
        conversationId: widget.conversationId,
        text: text,
        replyToMessageId: replyToMessageId,
      );
      ref.invalidate(messagesProvider(widget.conversationId));
      ref.invalidate(conversationListProvider);
      await Future<void>.delayed(const Duration(milliseconds: 100));
      if (mounted) _scrollToBottom();
    } on DioException catch (e) {
      if (_isNetworkError(e)) {
        // No connectivity right now — queue it instead of losing it. Shown
        // optimistically with a pending (clock) tick; ChatOutboxService
        // retries once connectivity or the SignalR hub comes back.
        final localId = pendingMessageId();
        ref.read(messagesProvider(widget.conversationId).notifier).append(
              ChatMessage(
                id: localId,
                conversationId: widget.conversationId,
                senderId: user.userId,
                senderName: user.displayName,
                order: 1 << 30, // sorts last until replaced by the real message
                text: text,
                sentAt: DateTime.now(),
                replyToMessageId: replyToMessageId,
                isPending: true,
              ),
            );
        ref.read(chatOutboxServiceProvider).enqueue(
              localId: localId,
              conversationId: widget.conversationId,
              text: text,
              replyToMessageId: replyToMessageId,
            );
        await Future<void>.delayed(const Duration(milliseconds: 100));
        if (mounted) _scrollToBottom();
      }
      // Non-network errors (validation, 4xx/5xx): drop, same as before —
      // the global error interceptor's SnackBar already told the user.
    } catch (_) {
      // Error SnackBar is shown by the global error interceptor.
    } finally {
      if (mounted) setState(() => _sending = false);
    }
  }

  bool _isNetworkError(DioException e) {
    switch (e.type) {
      case DioExceptionType.connectionError:
      case DioExceptionType.connectionTimeout:
      case DioExceptionType.sendTimeout:
      case DioExceptionType.receiveTimeout:
      case DioExceptionType.unknown:
        return true;
      default:
        return false;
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
                      _markAsRead();
                      return;
                    }

                    // Step A: jump to approximate position so the target item builds.
                    // Reversed list: offset 0 = bottom (newest). The unread
                    // messages are the last `initialUnreadCount` chronologically,
                    // i.e. closest to offset 0, so jump up from the bottom by
                    // that fraction of the total extent.
                    final maxExtent =
                        _scrollController.position.maxScrollExtent;
                    final approxOffset =
                        (widget.initialUnreadCount / messages.length) *
                            maxExtent;
                    _scrollController
                        .jumpTo(approxOffset.clamp(0.0, maxExtent));

                    // Step B: align the first unread item to the top, then mark as read.
                    // With reverse: true the scrollable's leading/trailing
                    // edges are swapped, so alignment 1.0 (trailing) is what
                    // lands the target at the visual top now.
                    WidgetsBinding.instance.addPostFrameCallback((_) {
                      final targetOrder = widget.lastReadMessageOrder + 1;
                      final key = _messageKeys[targetOrder];
                      if (key?.currentContext != null) {
                        Scrollable.ensureVisible(
                          key!.currentContext!,
                          alignment: 1.0,
                          duration: Duration.zero,
                        );
                      }
                      _markAsRead();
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
                    reverse: true,
                    padding: const EdgeInsets.fromLTRB(16, 20, 16, 12),
                    itemCount: messages.length,
                    itemBuilder: (context, i) {
                      // reverse: true — builder index 0 is the newest
                      // message (painted at the bottom); map back to the
                      // chronological index to reuse the same neighbor
                      // comparisons as before.
                      final chronoIndex = messages.length - 1 - i;
                      final m = messages[chronoIndex];
                      _messageKeys.putIfAbsent(m.order, () => GlobalKey());
                      final itemKey = _messageKeys[m.order]!;

                      final showTimestamp = chronoIndex == 0 ||
                          !_sameDay(
                              messages[chronoIndex - 1].sentAt, m.sentAt);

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
                      final isFirstInRun = chronoIndex == 0 ||
                          messages[chronoIndex - 1].senderId != m.senderId;
                      final isLastInRun = chronoIndex == messages.length - 1 ||
                          messages[chronoIndex + 1].senderId != m.senderId;
                      final isLastMessageOverall =
                          chronoIndex == messages.length - 1;
                      final showTicks = isMe &&
                          (m.id == _revealedMessageId ||
                              (_revealedMessageId == null &&
                                  isLastMessageOverall));

                      return KeyedSubtree(
                        key: itemKey,
                        child: Column(
                          children: [
                            if (showTimestamp)
                              _TimestampDivider(date: m.sentAt),
                            _SwipeToReplyRow(
                              onReply: () => _setReplyTarget(m),
                              child: _MessageRow(
                                text: m.text ?? '',
                                senderId: m.senderId,
                                senderName: isMe ? 'You' : m.senderName,
                                isMe: isMe,
                                showAvatar: isLastInRun,
                                showSenderLabel: isFirstInRun,
                                photoUrl: isMe
                                    ? widget.myPhotoUrl
                                    : widget.senderAvatars[m.senderId] ??
                                        widget.dmPhotoUrl,
                                myUserId: currentUserId,
                                isFirstInRun: isFirstInRun,
                                isLastInRun: isLastInRun,
                                status: isMe
                                    ? _statusFor(m, _peerLastReadMessageOrder,
                                        _deliveredMessageIds)
                                    : null,
                                showTicks: showTicks,
                                onTapBubble:
                                    isMe ? () => _toggleTicks(m.id) : null,
                                replyPreviewText: m.replyToMessageContent,
                              ),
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

          // ── Reply preview ─────────────────────────────
          if (_replyTarget != null)
            _ReplyPreviewBar(
              senderName: _replyTarget!.senderId == currentUserId
                  ? 'You'
                  : _replyTarget!.senderName,
              text: _replyTarget!.text ?? '',
              onCancel: _cancelReply,
            ),

          // ── Input bar ─────────────────────────────────
          _InputBar(
            controller: _messageController,
            focusNode: _textFieldFocusNode,
            sending: _sending,
            showEmojiPicker: _showEmojiPicker,
            onSend: _sendMessage,
            onToggleEmoji: _toggleEmojiPicker,
          ),
          if (_showEmojiPicker)
            SizedBox(
              height: 280,
              child: EmojiPicker(
                onEmojiSelected: (_, emoji) => _insertEmoji(emoji),
                config: Config(
                  emojiViewConfig: const EmojiViewConfig(
                    backgroundColor: _C.surface,
                  ),
                  bottomActionBarConfig: const BottomActionBarConfig(
                    backgroundColor: _C.surface,
                    buttonColor: _C.surface,
                    buttonIconColor: _C.textSecondary,
                  ),
                  categoryViewConfig: const CategoryViewConfig(
                    backgroundColor: _C.surface,
                    iconColorSelected: _C.textPrimary,
                    indicatorColor: _C.textPrimary,
                  ),
                  skinToneConfig: const SkinToneConfig(
                    dialogBackgroundColor: _C.surface,
                  ),
                  searchViewConfig: const SearchViewConfig(
                    backgroundColor: _C.surface,
                  ),
                ),
              ),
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
    required this.focusNode,
    required this.sending,
    required this.showEmojiPicker,
    required this.onSend,
    required this.onToggleEmoji,
  });

  final TextEditingController controller;
  final FocusNode focusNode;
  final bool sending;
  final bool showEmojiPicker;
  final VoidCallback onSend;
  final VoidCallback onToggleEmoji;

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
        color: _C.background,
        border: Border(
          top: BorderSide(color: _C.divider, width: 1),
        ),
      ),
      child: SafeArea(
        top: false,
        child: Row(
          crossAxisAlignment: CrossAxisAlignment.end,
          children: [
            MouseRegion(
              cursor: SystemMouseCursors.click,
              child: GestureDetector(
                onTap: widget.onToggleEmoji,
                child: SizedBox(
                  width: 40,
                  height: 40,
                  child: Icon(
                    widget.showEmojiPicker
                        ? Icons.keyboard_alt_outlined
                        : Icons.emoji_emotions_outlined,
                    size: 20,
                    color: _C.sendBtn,
                  ),
                ),
              ),
            ),
            const SizedBox(width: 10),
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
                  focusNode: widget.focusNode,
                  style: _T.inputText,
                  decoration: const InputDecoration.collapsed(
                    hintText: 'Message…',
                    hintStyle: _T.hintText,
                  ),
                  maxLines: null,
                  textInputAction: TextInputAction.send,
                  onSubmitted: (_) => widget.onSend(),
                  onTap: () {
                    if (widget.showEmojiPicker) widget.onToggleEmoji();
                  },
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
                      color: _hasText ? null : _C.avatarBg,
                      gradient: _hasText
                          ? const LinearGradient(
                              begin: Alignment.topLeft,
                              end: Alignment.bottomRight,
                              colors: [_C.bubbleGradientStart, _C.bubbleGradientEnd],
                            )
                          : null,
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
                            Icons.arrow_forward_rounded,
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
    required this.senderName,
    required this.isMe,
    required this.showAvatar,
    required this.showSenderLabel,
    required this.myUserId,
    required this.isFirstInRun,
    required this.isLastInRun,
    this.photoUrl,
    this.status,
    this.showTicks = false,
    this.onTapBubble,
    this.replyPreviewText,
  });

  final String text;
  final String senderId;
  final String senderName;
  final bool isMe;
  final bool showAvatar;
  final bool showSenderLabel;
  final String? photoUrl;
  final String myUserId;
  final bool isFirstInRun;
  final bool isLastInRun;

  /// Only set when [isMe] — the tick state to show for this message.
  final _MsgStatus? status;

  /// Whether the tick row is currently visible for this message.
  final bool showTicks;

  /// Tapping the bubble toggles [showTicks] — only set when [isMe].
  final VoidCallback? onTapBubble;

  /// Denormalised snippet of the quoted message, if this message is a reply.
  final String? replyPreviewText;

  @override
  Widget build(BuildContext context) {
    final topPad = isFirstInRun ? 10.0 : 2.0;

    if (isMe) {
      return Padding(
        padding: EdgeInsets.only(top: topPad),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.end,
          children: [
            if (showSenderLabel)
              Padding(
                padding: const EdgeInsets.only(right: 36, bottom: 3),
                child: Text(senderName, style: _T.senderLabel),
              ),
            Row(
              mainAxisAlignment: MainAxisAlignment.end,
              crossAxisAlignment: CrossAxisAlignment.end,
              children: [
                Flexible(
                  child: GestureDetector(
                    behavior: HitTestBehavior.opaque,
                    onTap: onTapBubble,
                    child: _Bubble(
                      text: text,
                      isMe: true,
                      isFirstInRun: isFirstInRun,
                      isLastInRun: isLastInRun,
                      replyPreviewText: replyPreviewText,
                    ),
                  ),
                ),
                const SizedBox(width: 8),
                SizedBox(
                  width: 28,
                  child: showAvatar
                      ? _Avatar(username: 'me', photoUrl: photoUrl)
                      : const SizedBox(),
                ),
              ],
            ),
            if (showTicks && status != null)
              Padding(
                padding: const EdgeInsets.only(top: 3, right: 36),
                child: _StatusTicks(status: status!),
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
              child: Text(senderName, style: _T.senderLabel),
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
                  replyPreviewText: replyPreviewText,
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
//  Status Ticks
// ─────────────────────────────────────────────
class _StatusTicks extends StatelessWidget {
  const _StatusTicks({required this.status});
  final _MsgStatus status;

  @override
  Widget build(BuildContext context) {
    if (status == _MsgStatus.pending) {
      return Icon(Icons.schedule, size: 13, color: _C.textTertiary);
    }
    final seen = status == _MsgStatus.seen;
    return Icon(
      status == _MsgStatus.sent ? Icons.check : Icons.done_all,
      size: 14,
      color: seen ? _C.seenTick : _C.textTertiary,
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
    this.replyPreviewText,
  });

  final String text;
  final bool isMe;
  final bool isFirstInRun;
  final bool isLastInRun;
  final String? replyPreviewText;

  BorderRadius get _radius {
    const r = Radius.circular(20);
    const rSmall = Radius.circular(6);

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
        color: isMe ? null : _C.theirBubble,
        gradient: isMe
            ? const LinearGradient(
                begin: Alignment.topLeft,
                end: Alignment.bottomRight,
                colors: [_C.bubbleGradientStart, _C.bubbleGradientEnd],
              )
            : null,
        borderRadius: _radius,
        boxShadow: isMe
            ? null
            : [
                BoxShadow(
                  color: _C.shadow,
                  blurRadius: 8,
                  offset: const Offset(0, 2),
                ),
              ],
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        mainAxisSize: MainAxisSize.min,
        children: [
          if (replyPreviewText != null && replyPreviewText!.isNotEmpty)
            Container(
              margin: const EdgeInsets.only(bottom: 6),
              padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 6),
              decoration: BoxDecoration(
                color: isMe
                    ? Colors.white.withValues(alpha: 0.18)
                    : Colors.black.withValues(alpha: 0.05),
                borderRadius: BorderRadius.circular(8),
                border: Border(
                  left: BorderSide(
                    color: isMe
                        ? Colors.white.withValues(alpha: 0.5)
                        : _C.textTertiary,
                    width: 2,
                  ),
                ),
              ),
              child: Text(
                replyPreviewText!,
                maxLines: 2,
                overflow: TextOverflow.ellipsis,
                style: TextStyle(
                  fontSize: 12,
                  height: 1.3,
                  color: isMe
                      ? Colors.white.withValues(alpha: 0.8)
                      : _C.textSecondary,
                ),
              ),
            ),
          Text(text, style: isMe ? _T.bubbleMy : _T.bubbleTheir),
        ],
      ),
    );
  }
}

// ─────────────────────────────────────────────
//  Swipe-to-reply (Messenger-style horizontal drag)
// ─────────────────────────────────────────────
class _SwipeToReplyRow extends StatefulWidget {
  const _SwipeToReplyRow({required this.child, required this.onReply});

  final Widget child;
  final VoidCallback onReply;

  @override
  State<_SwipeToReplyRow> createState() => _SwipeToReplyRowState();
}

class _SwipeToReplyRowState extends State<_SwipeToReplyRow>
    with SingleTickerProviderStateMixin {
  static const double _maxDragPx = 64.0;
  static const double _triggerDragPx = 48.0;

  late final AnimationController _controller = AnimationController(
    vsync: this,
    duration: const Duration(milliseconds: 180),
  )..addListener(() => setState(() {}));

  bool _triggeredThisDrag = false;

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  double get _offsetPx => _controller.value * _maxDragPx;

  void _onDragStart(DragStartDetails _) {
    _controller.stop();
    _triggeredThisDrag = false;
  }

  void _onDragUpdate(DragUpdateDetails details) {
    // Only rightward drag reveals the reply icon — leftward is ignored,
    // mirroring Messenger's single-direction swipe-to-reply.
    final nextPx =
        (_offsetPx + details.primaryDelta!).clamp(0.0, _maxDragPx);
    _controller.value = nextPx / _maxDragPx;
    if (!_triggeredThisDrag && nextPx >= _triggerDragPx) {
      _triggeredThisDrag = true;
      HapticFeedback.selectionClick();
    }
  }

  void _onDragEnd(DragEndDetails details) {
    if (_triggeredThisDrag) widget.onReply();
    _controller.animateTo(0, curve: Curves.easeOut);
  }

  @override
  Widget build(BuildContext context) {
    return GestureDetector(
      onHorizontalDragStart: _onDragStart,
      onHorizontalDragUpdate: _onDragUpdate,
      onHorizontalDragEnd: _onDragEnd,
      child: Stack(
        alignment: Alignment.centerLeft,
        children: [
          Opacity(
            opacity: (_offsetPx / _triggerDragPx).clamp(0.0, 1.0),
            child: const Padding(
              padding: EdgeInsets.only(left: 6),
              child: Icon(
                Icons.reply_rounded,
                size: 20,
                color: _C.iconSubtle,
              ),
            ),
          ),
          Transform.translate(
            offset: Offset(_offsetPx, 0),
            child: widget.child,
          ),
        ],
      ),
    );
  }
}

// ─────────────────────────────────────────────
//  Reply Preview Bar (above the input, while composing a reply)
// ─────────────────────────────────────────────
class _ReplyPreviewBar extends StatelessWidget {
  const _ReplyPreviewBar({
    required this.senderName,
    required this.text,
    required this.onCancel,
  });

  final String senderName;
  final String text;
  final VoidCallback onCancel;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.fromLTRB(16, 8, 8, 8),
      decoration: const BoxDecoration(
        color: _C.surface,
        border: Border(top: BorderSide(color: _C.divider, width: 1)),
      ),
      child: Row(
        children: [
          Container(
            width: 3,
            height: 32,
            decoration: BoxDecoration(
              borderRadius: BorderRadius.circular(2),
              gradient: const LinearGradient(
                begin: Alignment.topCenter,
                end: Alignment.bottomCenter,
                colors: [_C.bubbleGradientStart, _C.bubbleGradientEnd],
              ),
            ),
          ),
          const SizedBox(width: 10),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              mainAxisSize: MainAxisSize.min,
              children: [
                Text(
                  'Replying to $senderName',
                  style: const TextStyle(
                    fontSize: 12,
                    fontWeight: FontWeight.w600,
                    color: _C.textPrimary,
                    letterSpacing: 0.1,
                  ),
                ),
                const SizedBox(height: 2),
                Text(
                  text,
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: _T.hintText,
                ),
              ],
            ),
          ),
          MouseRegion(
            cursor: SystemMouseCursors.click,
            child: GestureDetector(
              onTap: onCancel,
              child: const Padding(
                padding: EdgeInsets.all(8),
                child: Icon(
                  Icons.close_rounded,
                  size: 18,
                  color: _C.iconSubtle,
                ),
              ),
            ),
          ),
        ],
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
      decoration: const BoxDecoration(
        shape: BoxShape.circle,
        gradient: LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: [_C.avatarGradientStart, _C.avatarGradientEnd],
        ),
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
          color: Colors.white,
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
