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

  /// Fetches the backend version and, by sending the stored JWT if present,
  /// a server-confirmed authentication status in a single round trip.
  /// Falls back to `isAuthenticated: false` if the backend is unreachable —
  /// the app lands on login, and the existing GoRouter redirect guard still
  /// recovers a real session once `authStateProvider` resolves.
  Future<({String version, bool isAuthenticated})> fetchStartupInfo() async {
    try {
      final token = await _secureStorage.read(key: ApiConstants.tokenStorageKey);
      final response = await _dio.get(
        ApiConstants.appVersionPath,
        options: token != null
            ? Options(headers: {'Authorization': 'Bearer $token'})
            : null,
      );
      final data = response.data as Map<String, dynamic>;
      return (
        version: data['version'] as String? ?? 'unknown',
        isAuthenticated: data['isAuthenticated'] as bool? ?? false,
      );
    } catch (_) {
      return (version: 'unknown', isAuthenticated: false);
    }
  }
}
