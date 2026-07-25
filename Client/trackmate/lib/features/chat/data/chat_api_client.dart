import 'package:dio/dio.dart';

import '../../../core/constants/api_constants.dart';
import '../domain/chat_message.dart';
import '../domain/chat_messages_page.dart';

/// API client for chat messages. Uses the same Dio as auth (token set after login).
class ChatApiClient {
  ChatApiClient(this._dio);

  final Dio _dio;

  /// Fetches a page of messages, newest-first cursor pagination.
  /// Pass [beforeOrder] (the previous page's nextCursor) to load the next
  /// older page. Returned messages are ascending (oldest first).
  Future<ChatMessagesPage> getMessages(
    String conversationId, {
    int? beforeOrder,
    int limit = 30,
  }) async {
    final response = await _dio.get(
      ApiConstants.messagesPath(conversationId),
      queryParameters: {
        'limit': limit,
        if (beforeOrder != null) 'beforeOrder': beforeOrder,
      },
      options: Options(extra: {'silent': true}),
    );
    final data = response.data as Map<String, dynamic>;
    final list = data['messages'] as List<dynamic>? ?? [];
    return ChatMessagesPage(
      messages:
          list.map((e) => _parseMessage(e as Map<String, dynamic>)).toList(),
      hasMore: data['hasMore'] as bool? ?? false,
      nextCursor: data['nextCursor'] as int?,
    );
  }

  Future<ChatMessage> sendMessage({
    required String conversationId,
    required String text,
    String? replyToMessageId,
  }) async {
    final response = await _dio.post(
      ApiConstants.messagesPath(conversationId),
      data: {
        'text': text,
        if (replyToMessageId != null) 'replyToMessageId': replyToMessageId,
      },
    );
    return _parseMessage(response.data as Map<String, dynamic>);
  }

  Future<void> markAsRead(String conversationId) async {
    await _dio.put(
      ApiConstants.markAsReadPath(conversationId),
      options: Options(extra: {'silent': true}),
    );
  }

  ChatMessage _parseMessage(Map<String, dynamic> d) {
    final senderId = d['senderId'] as String? ?? '';
    return ChatMessage(
      id: d['id'] as String? ?? '',
      conversationId: d['conversationId'] as String? ?? '',
      senderId: senderId,
      senderName: d['senderName'] as String? ?? senderId,
      order: d['order'] as int? ?? 0,
      text: d['text'] as String?,
      sentAt: _parseDate(d['sentAt']),
      isSystem: senderId == 'system',
      replyToMessageId: d['replyToMessageId'] as String?,
      replyToMessageContent: d['replyToMessageContent'] as String?,
      deliveredTo: (d['deliveredTo'] as List<dynamic>?)
              ?.map((e) => e as String)
              .toList() ??
          const [],
    );
  }

  DateTime _parseDate(dynamic v) {
    if (v == null) return DateTime.now();
    if (v is String) return DateTime.tryParse(v) ?? DateTime.now();
    return DateTime.now();
  }
}
