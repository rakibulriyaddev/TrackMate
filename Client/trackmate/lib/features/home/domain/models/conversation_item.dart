/// A conversation entry as returned by GET /api/social/conversations.
class Conversation {
  const Conversation({
    required this.conversationId,
    required this.title,
    required this.updatedAt,
    this.photoUrl,
    this.lastMessagePreview,
    this.unreadCount = 0,
    this.lastReadMessageOrder = 0,
    this.totalMessages = 0,
    this.isMuted = false,
    this.isPinned = false,
    this.isArchived = false,
    this.isGroup = false,
    this.groupId,
    this.peerLastLocationAt,
    this.peerLastReadMessageOrder,
  });

  final String conversationId;
  final String title;
  final String? photoUrl;
  final String? lastMessagePreview;
  final int unreadCount;
  final int lastReadMessageOrder;
  final int totalMessages;
  final DateTime updatedAt;
  final bool isMuted;
  final bool isPinned;
  final bool isArchived;
  final bool isGroup;
  final String? groupId;

  /// DM peer's last location fix — null for groups or if the peer has
  /// never shared their location.
  final DateTime? peerLastLocationAt;

  /// DM peer's own read cursor (their `LastReadMessageOrder`) — null for
  /// groups. Used to derive "seen" ticks on my own outgoing messages.
  final int? peerLastReadMessageOrder;

  bool get hasUnread => unreadCount > 0;

  /// True if the DM peer's location was pulled within the last minute.
  /// A present-but-stale location does not count as active.
  bool get isActive =>
      peerLastLocationAt != null &&
      DateTime.now().difference(peerLastLocationAt!) <
          const Duration(minutes: 1);

  String get avatarInitial => title.isNotEmpty ? title[0].toUpperCase() : '?';

  factory Conversation.fromJson(Map<String, dynamic> json) {
    return Conversation(
      conversationId: json['conversationId'] as String? ?? '',
      title: json['title'] as String? ?? '',
      photoUrl: json['photoUrl'] as String?,
      lastMessagePreview: json['lastMessagePreview'] as String?,
      unreadCount: json['unreadCount'] as int? ?? 0,
      lastReadMessageOrder: json['lastReadMessageOrder'] as int? ?? 0,
      totalMessages: json['totalMessages'] as int? ?? 0,
      updatedAt: json['updatedAt'] != null
          ? DateTime.tryParse(json['updatedAt'] as String) ?? DateTime.now()
          : DateTime.now(),
      isMuted: json['isMuted'] as bool? ?? false,
      isPinned: json['isPinned'] as bool? ?? false,
      isArchived: json['isArchived'] as bool? ?? false,
      isGroup: json['isGroup'] as bool? ?? false,
      groupId: json['groupId'] as String?,
      peerLastLocationAt: json['peerLastLocationAt'] != null
          ? DateTime.tryParse(json['peerLastLocationAt'] as String)
          : null,
      peerLastReadMessageOrder: json['peerLastReadMessageOrder'] as int?,
    );
  }
}
