import 'package:dio/dio.dart';
import 'package:flutter/material.dart';

import '../../../core/constants/api_constants.dart';
import '../../../core/utils/error_utils.dart';

/// Dio-based HTTP client for auth API calls.
class AuthApiClient {
  AuthApiClient({String? baseUrl}) : _dio = Dio(BaseOptions(baseUrl: baseUrl ?? ApiConstants.baseUrl)) {
    _dio.options.headers['Content-Type'] = 'application/json';
    _dio.options.headers['Accept'] = 'application/json';
  }

  final Dio _dio;

  // Separate Dio instance for refresh calls — avoids triggering the interceptor
  // on the refresh request itself (which would cause an infinite loop).
  late final Dio _refreshDio = Dio(BaseOptions(baseUrl: _dio.options.baseUrl))
    ..options.headers['Content-Type'] = 'application/json'
    ..options.headers['Accept'] = 'application/json';

  bool _isRefreshing = false;

  Dio get dio => _dio;

  /// Add auth token to requests. Call after login/register.
  void setAuthToken(String token) {
    _dio.options.headers['Authorization'] = 'Bearer $token';
  }

  /// Remove auth token.
  void clearAuthToken() {
    _dio.options.headers.remove('Authorization');
  }

  /// Set up the 401 interceptor. Call once after the client is created.
  /// [onRefresh] should return the new access token or throw on failure.
  /// [onRefreshFailed] is called when the refresh itself fails — use it to force logout.
  void setupRefreshInterceptor({
    required Future<String> Function() onRefresh,
    required void Function() onRefreshFailed,
  }) {
    _dio.interceptors.add(
      InterceptorsWrapper(
        onError: (DioException error, ErrorInterceptorHandler handler) async {
          final isUnauthorized = error.response?.statusCode == 401;
          final isRefreshEndpoint =
              error.requestOptions.path.contains(ApiConstants.refreshPath);

          if (!isUnauthorized || isRefreshEndpoint || _isRefreshing) {
            return handler.next(error);
          }

          _isRefreshing = true;
          try {
            final newAccessToken = await onRefresh();
            // Retry the original request with the new token
            final retryOptions = error.requestOptions
              ..headers['Authorization'] = 'Bearer $newAccessToken';
            final retryResponse = await _dio.fetch(retryOptions);
            handler.resolve(retryResponse);
          } catch (_) {
            onRefreshFailed();
            handler.next(error);
          } finally {
            _isRefreshing = false;
          }
        },
      ),
    );
  }

  /// Add a global error interceptor that shows a SnackBar for every non-2xx
  /// response unless the request is marked silent or it's a 401 (handled by
  /// the refresh interceptor).
  void setupErrorInterceptor(GlobalKey<ScaffoldMessengerState> messengerKey) {
    _dio.interceptors.add(
      InterceptorsWrapper(
        onError: (DioException error, ErrorInterceptorHandler handler) {
          final silent = error.requestOptions.extra['silent'] == true;
          final is401 = error.response?.statusCode == 401;

          if (!silent && !is401) {
            final message = getUserFriendlyErrorMessage(error);
            messengerKey.currentState?.showSnackBar(
              SnackBar(
                content: Text(
                  message,
                  style: const TextStyle(fontSize: 13, color: Colors.white),
                ),
                behavior: SnackBarBehavior.floating,
                backgroundColor: const Color(0xFF111111),
                shape: RoundedRectangleBorder(
                  borderRadius: BorderRadius.circular(10),
                ),
                margin: const EdgeInsets.all(16),
              ),
            );
          }

          handler.next(error);
        },
      ),
    );
  }

  /// POST to register endpoint.
  Future<Map<String, dynamic>> register({
    required String fullName,
    required String username,
    required String password,
  }) async {
    final response = await _dio.post(
      ApiConstants.registerPath,
      data: {
        'fullName': fullName,
        'username': username,
        'password': password,
      },
    );
    return response.data as Map<String, dynamic>;
  }

  /// POST to login endpoint.
  Future<Map<String, dynamic>> login({
    required String username,
    required String password,
  }) async {
    final response = await _dio.post(
      ApiConstants.loginPath,
      data: {
        'username': username,
        'password': password,
      },
    );
    return response.data as Map<String, dynamic>;
  }

  /// POST to refresh endpoint. Uses a dedicated Dio instance to avoid
  /// triggering the 401 interceptor recursively.
  Future<Map<String, dynamic>> refresh({required String refreshToken}) async {
    final response = await _refreshDio.post(
      ApiConstants.refreshPath,
      data: {'refreshToken': refreshToken},
    );
    return response.data as Map<String, dynamic>;
  }
}
