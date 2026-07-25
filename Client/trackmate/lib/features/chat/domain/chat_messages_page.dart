import 'chat_message.dart';

/// One page of a cursor-paginated conversation history fetch.
/// [messages] is ascending (oldest first). [nextCursor] is the Order to
/// pass as beforeOrder to fetch the next (older) page.
class ChatMessagesPage {
  const ChatMessagesPage({
    required this.messages,
    required this.hasMore,
    required this.nextCursor,
  });

  final List<ChatMessage> messages;
  final bool hasMore;
  final int? nextCursor;
}
