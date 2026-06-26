import 'dart:convert';

import 'package:flutter_secure_storage/flutter_secure_storage.dart';

import '../../../core/constants/api_constants.dart';
import '../../../app.dart';
import '../domain/models/auth_user.dart';
import 'auth_api_client.dart';
import 'oauth/oauth_provider.dart';

/// Repository for authentication operations.
class AuthRepository {
  AuthRepository({
    required AuthApiClient apiClient,
    required OAuthProvider oauthProvider,
    FlutterSecureStorage? secureStorage,
  })  : _apiClient = apiClient,
        _oauthProvider = oauthProvider,
        _secureStorage = secureStorage ?? const FlutterSecureStorage() {
    // Wire up the 401 interceptor so expired access tokens are silently refreshed.
    _apiClient.setupRefreshInterceptor(
      onRefresh: _performRefresh,
      onRefreshFailed: _clearStoredTokens,
    );
    _apiClient.setupErrorInterceptor(scaffoldMessengerKey);
  }

  final AuthApiClient _apiClient;
  final OAuthProvider _oauthProvider;
  final FlutterSecureStorage _secureStorage;

  Future<AuthUser?> getStoredUser() async {
    final token = await _secureStorage.read(key: ApiConstants.tokenStorageKey);
    final refreshToken = await _secureStorage.read(key: ApiConstants.refreshTokenStorageKey);
    final displayName = await _secureStorage.read(key: ApiConstants.displayNameStorageKey);
    final userId = await _secureStorage.read(key: ApiConstants.userIdStorageKey);

    if (token != null && refreshToken != null && displayName != null && userId != null) {
      _apiClient.setAuthToken(token);
      return AuthUser(userId: userId, displayName: displayName, token: token, refreshToken: refreshToken);
    }
    return null;
  }

  Future<AuthUser> signInWithOAuth(OAuthProvider provider) async {
    final idToken = await provider.getIdToken();
    if (idToken == null) throw Exception('Sign-in cancelled');

    final data = await _apiClient.signInWithOAuth(
      provider: provider.providerName,
      idToken: idToken,
    );
    return await _handleAuthResponse(data);
  }

  Future<void> logout() async {
    await _oauthProvider.signOut();
    await _clearStoredTokens();
    _apiClient.clearAuthToken();
  }

  /// Silently exchanges the stored refresh token for a new access token.
  /// Returns the updated [AuthUser] or throws if the refresh token is invalid.
  Future<AuthUser> refreshSession() async {
    final newAccessToken = await _performRefresh();

    final displayName = await _secureStorage.read(key: ApiConstants.displayNameStorageKey) ?? '';
    final userId = await _secureStorage.read(key: ApiConstants.userIdStorageKey) ?? '';
    final refreshToken = await _secureStorage.read(key: ApiConstants.refreshTokenStorageKey) ?? '';

    return AuthUser(
      userId: userId,
      displayName: displayName,
      token: newAccessToken,
      refreshToken: refreshToken,
    );
  }

  // ─── Internals ────────────────────────────────────────────────────────────

  /// Called by the 401 interceptor. Fetches new tokens using the stored
  /// refresh token, updates storage + Dio headers, and returns the new
  /// access token so the interceptor can retry the original request.
  Future<String> _performRefresh() async {
    final storedRefreshToken = await _secureStorage.read(
      key: ApiConstants.refreshTokenStorageKey,
    );
    if (storedRefreshToken == null) throw Exception('No refresh token stored');

    final data = await _apiClient.refresh(refreshToken: storedRefreshToken);

    final newAccessToken = _pickString(data, ['accessToken', 'AccessToken']);
    final newRefreshToken = _pickString(data, ['refreshToken', 'RefreshToken']);

    if (newAccessToken == null || newRefreshToken == null) {
      throw Exception('Refresh response missing tokens');
    }

    await _secureStorage.write(key: ApiConstants.tokenStorageKey, value: newAccessToken);
    await _secureStorage.write(key: ApiConstants.refreshTokenStorageKey, value: newRefreshToken);
    _apiClient.setAuthToken(newAccessToken);

    return newAccessToken;
  }

  /// Clears all stored tokens. Called on logout or when refresh fails.
  Future<void> _clearStoredTokens() async {
    await _secureStorage.delete(key: ApiConstants.tokenStorageKey);
    await _secureStorage.delete(key: ApiConstants.refreshTokenStorageKey);
    await _secureStorage.delete(key: ApiConstants.displayNameStorageKey);
    await _secureStorage.delete(key: ApiConstants.userIdStorageKey);
  }

  Future<AuthUser> _handleAuthResponse(Map<String, dynamic> data) async {
    final accessToken = _pickString(data, ['accessToken', 'AccessToken']);
    final refreshToken = _pickString(data, ['refreshToken', 'RefreshToken']);

    if (accessToken == null) throw Exception('No access token in response');
    if (refreshToken == null) throw Exception('No refresh token in response');

    final userId = _extractClaimFromJwt(accessToken, 'UserId') ?? '';
    final displayName = _extractClaimFromJwt(accessToken, 'Username') ?? '';

    final user = AuthUser(
      userId: userId,
      displayName: displayName,
      token: accessToken,
      refreshToken: refreshToken,
    );
    await _storeUser(user);
    _apiClient.setAuthToken(accessToken);
    return user;
  }

  Future<void> _storeUser(AuthUser user) async {
    await _secureStorage.write(
      key: ApiConstants.tokenStorageKey,
      value: user.token,
    );
    await _secureStorage.write(
      key: ApiConstants.refreshTokenStorageKey,
      value: user.refreshToken,
    );
    await _secureStorage.write(
      key: ApiConstants.displayNameStorageKey,
      value: user.displayName,
    );
    await _secureStorage.write(
      key: ApiConstants.userIdStorageKey,
      value: user.userId,
    );
  }

  /// Decodes the JWT payload and extracts a named claim.
  String? _extractClaimFromJwt(String token, String claim) {
    try {
      final parts = token.split('.');
      if (parts.length != 3) return null;
      final payload = base64Url.normalize(parts[1]);
      final payloadJson = utf8.decode(base64Url.decode(payload));
      final map = json.decode(payloadJson) as Map<String, dynamic>;
      return map[claim] as String?;
    } catch (_) {
      return null;
    }
  }

  /// Try multiple key casings since the backend may serialize differently.
  String? _pickString(Map<String, dynamic> map, List<String> keys) {
    for (final key in keys) {
      final val = map[key];
      if (val is String && val.isNotEmpty) return val;
    }
    return null;
  }
}
