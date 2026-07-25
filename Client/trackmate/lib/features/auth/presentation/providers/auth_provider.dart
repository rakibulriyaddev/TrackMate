import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/services/location_upload_service.dart';
import '../../data/auth_api_client.dart';
import '../../data/auth_repository.dart';
import '../../data/oauth/google_sign_in_provider.dart';
import '../../data/oauth/oauth_provider.dart';
import '../../domain/models/auth_user.dart';

/// Auth state: null = not loaded/not authenticated, AuthUser = authenticated.
typedef AuthState = AsyncValue<AuthUser?>;

/// Single Google sign-in provider instance shared across the app.
final googleSignInProviderInstance = GoogleSignInProvider();

/// Provider for the auth API client.
final authApiClientProvider = Provider<AuthApiClient>((ref) {
  return AuthApiClient();
});

/// Provider for the auth repository.
final authRepositoryProvider = Provider<AuthRepository>((ref) {
  final apiClient = ref.watch(authApiClientProvider);
  return AuthRepository(
    apiClient: apiClient,
    oauthProvider: googleSignInProviderInstance,
  );
});

/// Provider for auth state. Loads stored user on init, refreshes if token expired.
final authStateProvider =
    AsyncNotifierProvider<AuthNotifier, AuthUser?>(AuthNotifier.new);

class AuthNotifier extends AsyncNotifier<AuthUser?> {
  // Token freshness is already decided by SplashScreen's call to
  // api/app/authenticate (see AppVersionService.fetchStartupInfo) before
  // App() ever mounts — that's the single place expiry gets checked and the
  // refresh token gets used. This just trusts what's in storage by the time
  // anything reads this provider.
  @override
  Future<AuthUser?> build() async {
    final repository = ref.read(authRepositoryProvider);
    return repository.getStoredUser();
  }

  Future<void> signInWithOAuth(OAuthProvider provider) async {
    state = const AsyncLoading();
    state = await AsyncValue.guard(() async {
      final repository = ref.read(authRepositoryProvider);
      return repository.signInWithOAuth(provider);
    });
  }

  Future<void> logout() async {
    final repository = ref.read(authRepositoryProvider);
    await repository.logout();
    // No signed-in user left to locate — stop the foreground service rather
    // than let it keep polling GPS/uploading with a stale token.
    ref.read(locationUploadServiceProvider).stop();
    state = const AsyncData(null);
  }
}
