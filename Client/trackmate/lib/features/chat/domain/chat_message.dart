/// A single chat message from the API.
class ChatMessage {
  const ChatMessage({
    required this.id,
    required this.conversationId,
    required this.senderId,
    required this.senderName,
    required this.order,
    this.text,
    required this.sentAt,
    this.isSystem = false,
    this.replyToMessageId,
    this.replyToMessageContent,
    this.isPending = false,
    this.deliveredTo = const [],
  });

  final String id;
  final String conversationId;
  final String senderId;
  final String senderName;
  final int order;
  final String? text;
  final DateTime sentAt;
  final bool isSystem;
  final String? replyToMessageId;
  final String? replyToMessageContent;

  /// True for an outbox-queued message that hasn't reached the server yet
  /// (sent while offline) — [id] is a locally generated placeholder, not a
  /// real server ID, until [ChatOutboxService] swaps it for the real message.
  final bool isPending;

  /// UserIds who have live-acked receipt (server-persisted) — a non-empty
  /// list means at least one recipient has it, independent of whether the
  /// live "delivered" SignalR event was actually received by this client.
  final List<String> deliveredTo;
}
