import 'dart:convert';

import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../data/auth_api_client.dart';
import '../../data/auth_repository.dart';
import '../../domain/models/auth_user.dart';

/// Auth state: null = not loaded/not authenticated, AuthUser = authenticated.
typedef AuthState = AsyncValue<AuthUser?>;

/// Provider for the auth API client.
final authApiClientProvider = Provider<AuthApiClient>((ref) {
  return AuthApiClient();
});

/// Provider for the auth repository.
final authRepositoryProvider = Provider<AuthRepository>((ref) {
  final apiClient = ref.watch(authApiClientProvider);
  return AuthRepository(apiClient: apiClient);
});

/// Provider for auth state. Loads stored user on init, refreshes if token expired.
final authStateProvider =
    AsyncNotifierProvider<AuthNotifier, AuthUser?>(AuthNotifier.new);

class AuthNotifier extends AsyncNotifier<AuthUser?> {
  @override
  Future<AuthUser?> build() async {
    final repository = ref.read(authRepositoryProvider);
    final user = await repository.getStoredUser();

    if (user == null) return null;

    // If the access token is already expired, attempt a silent refresh
    // before handing the user back to the app.
    if (_isTokenExpired(user.token)) {
      try {
        return await repository.refreshSession();
      } catch (_) {
        // Refresh failed — treat as logged out
        await repository.logout();
        return null;
      }
    }

    return user;
  }

  Future<void> register({
    required String fullName,
    required String username,
    required String password,
  }) async {
    state = const AsyncLoading();
    state = await AsyncValue.guard(() async {
      final repository = ref.read(authRepositoryProvider);
      return repository.register(
        fullName: fullName,
        username: username,
        password: password,
      );
    });
  }

  Future<void> login({
    required String username,
    required String password,
  }) async {
    state = const AsyncLoading();
    state = await AsyncValue.guard(() async {
      final repository = ref.read(authRepositoryProvider);
      return repository.login(username: username, password: password);
    });
  }

  Future<void> logout() async {
    final repository = ref.read(authRepositoryProvider);
    await repository.logout();
    state = const AsyncData(null);
  }

  /// Decodes the JWT exp claim and checks if the token has expired.
  bool _isTokenExpired(String token) {
    try {
      final parts = token.split('.');
      if (parts.length != 3) return true;
      final payload = base64Url.normalize(parts[1]);
      final json = utf8.decode(base64Url.decode(payload));
      final map = jsonDecode(json) as Map<String, dynamic>;
      final exp = map['exp'];
      if (exp == null) return false;
      final expiry = DateTime.fromMillisecondsSinceEpoch((exp as int) * 1000, isUtc: true);
      return DateTime.now().toUtc().isAfter(expiry);
    } catch (_) {
      return false;
    }
  }
}
