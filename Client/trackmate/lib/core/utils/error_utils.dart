import 'package:dio/dio.dart';

/// Extracts a user-friendly error message from API/network errors.
String getUserFriendlyErrorMessage(Object error, {String fallback = 'Something went wrong'}) {
  if (error is DioException) {
    final data = error.response?.data;

    if (data is String && data.isNotEmpty) return data;

    if (data is Map) {
      final message = data['message'] ?? data['Message'] ?? data['error'] ?? data['Error'];
      if (message != null && message.toString().isNotEmpty) return message.toString();
    }

    final status = error.response?.statusCode;
    if (status == 401) return 'Session expired. Please sign in again.';
    if (status == 403) return 'You don\'t have permission to do this.';
    if (status == 404) return 'Not found.';
    if (status != null && status >= 500) return 'Server error. Please try again.';

    if (error.type == DioExceptionType.connectionTimeout ||
        error.type == DioExceptionType.receiveTimeout ||
        error.type == DioExceptionType.sendTimeout) {
      return 'Request timed out. Check your connection.';
    }
    if (error.type == DioExceptionType.connectionError) {
      return 'No internet connection.';
    }

    return error.message ?? fallback;
  }
  final msg = error.toString();
  return msg.isNotEmpty ? msg.substring(0, msg.length.clamp(0, 120)) : fallback;
}
