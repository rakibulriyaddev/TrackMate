/// A single chat message from the API.
class ChatMessage {
  const ChatMessage({
    required this.id,
    required this.conversationId,
    required this.senderId,
    required this.order,
    this.text,
    required this.sentAt,
    this.isSystem = false,
  });

  final String id;
  final String conversationId;
  final String senderId;
  final int order;
  final String? text;
  final DateTime sentAt;
  final bool isSystem;
}
