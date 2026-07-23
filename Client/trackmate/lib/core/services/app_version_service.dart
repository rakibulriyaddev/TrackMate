import 'package:dio/dio.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:package_info_plus/package_info_plus.dart';

import '../constants/api_constants.dart';

/// Resolves the frontend (pubspec) version and backend (assembly) version.
/// The two are versioned and released independently.
class AppVersionService {
  AppVersionService({Dio? dio, FlutterSecureStorage? secureStorage})
      : _dio = dio ?? Dio(BaseOptions(baseUrl: ApiConstants.baseUrl)),
        _secureStorage = secureStorage ?? const FlutterSecureStorage();

  final Dio _dio;
  final FlutterSecureStorage _secureStorage;

  Future<String> getFrontendVersion() async {
    final info = await PackageInfo.fromPlatform();
    return info.version;
  }

  /// Fetches the backend version and, in the same round trip, resolves the
  /// single authoritative auth decision for app startup: sends the stored
  /// access token + refresh token to `api/app/authenticate`, which validates
  /// the access token and silently rotates it via the refresh token if
  /// expired. Rotated tokens are persisted here so `authStateProvider` picks
  /// up a fresh session with no refresh work of its own — this is the only
  /// place that decision gets made, so `SplashScreen` never hands off to a
  /// stale login/home guess. Throws on any failure (unreachable backend,
  /// timeout, bad payload); callers must surface an error and let the user
  /// retry rather than defaulting the route.
  Future<({String version, bool isAuthenticated})> fetchStartupInfo() async {
    final token = await _secureStorage.read(key: ApiConstants.tokenStorageKey);
    final refreshToken = await _secureStorage.read(key: ApiConstants.refreshTokenStorageKey);

    final response = await _dio.post(
      ApiConstants.authenticatePath,
      data: {'refreshToken': refreshToken},
      options: token != null
          ? Options(headers: {'Authorization': 'Bearer $token'})
          : null,
    );
    final data = response.data as Map<String, dynamic>;
    final isAuthenticated = data['isAuthenticated'] as bool;

    if (isAuthenticated) {
      final newAccessToken = data['accessToken'] as String?;
      final newRefreshToken = data['refreshToken'] as String?;
      if (newAccessToken != null && newRefreshToken != null) {
        await _secureStorage.write(key: ApiConstants.tokenStorageKey, value: newAccessToken);
        await _secureStorage.write(key: ApiConstants.refreshTokenStorageKey, value: newRefreshToken);
      }
    } else {
      await _secureStorage.delete(key: ApiConstants.tokenStorageKey);
      await _secureStorage.delete(key: ApiConstants.refreshTokenStorageKey);
      await _secureStorage.delete(key: ApiConstants.displayNameStorageKey);
      await _secureStorage.delete(key: ApiConstants.userIdStorageKey);
    }

    return (
      version: data['version'] as String,
      isAuthenticated: isAuthenticated,
    );
  }
}
