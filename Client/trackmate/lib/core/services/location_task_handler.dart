import 'package:connectivity_plus/connectivity_plus.dart';
import 'package:flutter_foreground_task/flutter_foreground_task.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:geolocator/geolocator.dart';

import '../../features/auth/data/auth_api_client.dart';
import '../../features/home/data/social_api_client.dart';
import '../constants/api_constants.dart';

/// Entry point for the foreground service's own isolate — runs independently
/// of the main Flutter engine, so it keeps ticking while the app is
/// minimized or fully closed (as long as Android hasn't killed the service).
@pragma('vm:entry-point')
void locationTaskHandlerCallback() {
  FlutterForegroundTask.setTaskHandler(LocationTaskHandler());
}

/// Background-isolate counterpart of the old `LocationUploadService` timer.
/// Has no Riverpod container, so it builds its own auth-aware Dio client by
/// reading tokens straight from secure storage — same fields/keys
/// `AuthRepository` uses in the main isolate.
class LocationTaskHandler extends TaskHandler {
  final _secureStorage = const FlutterSecureStorage();
  AuthApiClient? _apiClient;
  SocialApiClient? _client;

  @override
  Future<void> onStart(DateTime timestamp, TaskStarter starter) async {
    final apiClient = AuthApiClient();
    apiClient.setupRefreshInterceptor(
      onRefresh: _performRefresh,
      onRefreshFailed: () async {},
    );
    final token = await _secureStorage.read(key: ApiConstants.tokenStorageKey);
    if (token != null) apiClient.setAuthToken(token);
    _apiClient = apiClient;
    _client = SocialApiClient(apiClient.dio);
  }

  @override
  void onRepeatEvent(DateTime timestamp) {
    _tick();
  }

  Future<void> _tick() async {
    final client = _client;
    if (client == null) return;

    // Skip the tick entirely with no network — avoids a guaranteed failure
    // and mirrors the main isolate's `locationAvailableNotifier` gate.
    final connectivity = await Connectivity().checkConnectivity();
    if (connectivity.contains(ConnectivityResult.none)) return;

    try {
      final pos = await Geolocator.getCurrentPosition(
        locationSettings: const LocationSettings(accuracy: LocationAccuracy.high),
      );
      await client.updateLocation(
        latitude: pos.latitude,
        longitude: pos.longitude,
        accuracy: pos.accuracy,
      );
    } catch (_) {
      // Silently ignore — next tick will retry.
    }
  }

  @override
  Future<void> onDestroy(DateTime timestamp) async {
    _apiClient = null;
    _client = null;
  }

  /// Mirrors `AuthRepository._performRefresh` — the main isolate's refresh
  /// interceptor isn't reachable from here, so this isolate needs its own.
  /// Reuses the same [AuthApiClient] (and thus the same `Dio`/`SocialApiClient`
  /// pairing set up in [onStart]) rather than building a fresh one, so the
  /// refreshed token actually reaches the client this handler uploads with.
  Future<String> _performRefresh() async {
    final apiClient = _apiClient;
    if (apiClient == null) throw Exception('Auth client not initialized');

    final storedRefreshToken =
        await _secureStorage.read(key: ApiConstants.refreshTokenStorageKey);
    if (storedRefreshToken == null) throw Exception('No refresh token stored');

    final data = await apiClient.refresh(refreshToken: storedRefreshToken);
    final newAccessToken = data['accessToken'] as String? ?? data['AccessToken'] as String?;
    final newRefreshToken = data['refreshToken'] as String? ?? data['RefreshToken'] as String?;
    if (newAccessToken == null || newRefreshToken == null) {
      throw Exception('Refresh response missing tokens');
    }

    await _secureStorage.write(key: ApiConstants.tokenStorageKey, value: newAccessToken);
    await _secureStorage.write(key: ApiConstants.refreshTokenStorageKey, value: newRefreshToken);
    apiClient.setAuthToken(newAccessToken);
    return newAccessToken;
  }
}
