import 'package:dio/dio.dart';
import 'package:package_info_plus/package_info_plus.dart';

import '../constants/api_constants.dart';

/// Resolves the frontend (pubspec) version and backend (assembly) version.
/// The two are versioned and released independently.
class AppVersionService {
  AppVersionService({Dio? dio})
      : _dio = dio ?? Dio(BaseOptions(baseUrl: ApiConstants.baseUrl));

  final Dio _dio;

  Future<String> getFrontendVersion() async {
    final info = await PackageInfo.fromPlatform();
    return info.version;
  }

  /// Returns null if the backend is unreachable — callers should skip the
  /// update check rather than block on it.
  Future<String?> getBackendVersion() async {
    try {
      final response = await _dio.get(ApiConstants.appVersionPath);
      return response.data['version'] as String?;
    } catch (_) {
      return null;
    }
  }
}
