import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../features/auth/data/auth_api_client.dart';
import '../features/auth/data/auth_repository.dart';
import '../features/auth/presentation/providers/auth_provider.dart';

/// App-level provider overrides for testing or custom configuration.
List<Override> createAppOverrides({
  AuthApiClient? authApiClient,
  AuthRepository? authRepository,
}) {
  return <Override>[
    if (authApiClient != null) authApiClientProvider.overrideWithValue(authApiClient),
    if (authRepository != null) authRepositoryProvider.overrideWithValue(authRepository),
  ];
}
