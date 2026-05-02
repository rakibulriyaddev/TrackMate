import 'dart:async';

import 'package:signalr_netcore/signalr_client.dart';

import '../constants/api_constants.dart';
import '../../features/chat/domain/chat_message.dart';

class SignalRService {
  HubConnection? _connection;
  final _controller = StreamController<ChatMessage>.broadcast();

  Stream<ChatMessage> get onNewMessage => _controller.stream;

  bool get isConnected =>
      _connection?.state == HubConnectionState.Connected;

  Future<void> connect(String token) async {
    if (isConnected) return;

    _connection = HubConnectionBuilder()
        .withUrl(
          '${ApiConstants.baseUrl}/hubs/chat',
          options: HttpConnectionOptions(
            accessTokenFactory: () async => token,
          ),
        )
        .withAutomaticReconnect()
        .build();

    _connection!.on('NewMessage', (args) {
      if (args == null || args.isEmpty) return;
      final data = args[0] as Map<String, dynamic>?;
      if (data == null) return;
      final senderId = data['senderId'] as String? ?? '';
      final message = ChatMessage(
        id: data['id'] as String? ?? '',
        conversationId: data['conversationId'] as String? ?? '',
        senderId: senderId,
        senderName: data['senderName'] as String? ?? senderId,
        order: data['order'] as int? ?? 0,
        text: data['text'] as String?,
        sentAt: _parseDate(data['sentAt']),
        isSystem: senderId == 'system',
      );
      _controller.add(message);
    });

    await _connection!.start();
  }

  Future<void> disconnect() async {
    await _connection?.stop();
    _connection = null;
  }

  DateTime _parseDate(dynamic v) {
    if (v is String) return DateTime.tryParse(v) ?? DateTime.now();
    return DateTime.now();
  }
}
