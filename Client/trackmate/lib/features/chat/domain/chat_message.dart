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
}
