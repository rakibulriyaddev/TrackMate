import 'package:dio/dio.dart';

/// Extracts a user-friendly error message from API/network errors.
String getUserFriendlyErrorMessage(Object error, {String fallback = 'Something went wrong'}) {
  if (error is DioException) {
    final response = error.response;
    if (response?.data is Map) {
      final data = response!.data as Map<dynamic, dynamic>;
      final message = data['message'] ?? data['Message'] ?? data['error'] ?? data['Error'];
      if (message != null && message.toString().isNotEmpty) {
        return message.toString();
      }
    }
    if (response?.statusCode == 401) {
      return 'Invalid username or password';
    }
    if (response?.statusCode == 400) {
      return 'Invalid request. Please check your input.';
    }
    if (error.type == DioExceptionType.connectionTimeout ||
        error.type == DioExceptionType.receiveTimeout ||
        error.type == DioExceptionType.sendTimeout) {
      return 'Connection timeout. Please try again.';
    }
    if (error.type == DioExceptionType.connectionError) {
      return 'Could not connect. Check your internet connection.';
    }
    return error.message ?? fallback;
  }
  final msg = error.toString();
  if (msg.length > 100) {
    return msg.substring(0, 100);
  }
  return msg.isNotEmpty ? msg : fallback;
}
