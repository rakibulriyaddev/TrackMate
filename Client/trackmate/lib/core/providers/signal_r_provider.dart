import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../features/auth/presentation/providers/auth_provider.dart';
import '../services/signal_r_service.dart';

/// Singleton SignalR service — lives for the lifetime of the app.
final signalRServiceProvider = Provider<SignalRService>((ref) {
  final service = SignalRService();
  ref.onDispose(service.disconnect);
  return service;
});

/// Watches auth state and connects/disconnects the hub automatically.
/// Read this provider from HomeScreen to activate it.
final signalRConnectionProvider = FutureProvider<void>((ref) async {
  final user = ref.watch(authStateProvider).valueOrNull;
  final service = ref.read(signalRServiceProvider);
  if (user != null) {
    // Reads from secure storage (not authStateProvider) on every (re)connect
    // attempt — the Dio 401 interceptor's silent refresh writes rotated
    // tokens straight to storage without ever touching authStateProvider's
    // in-memory state, so that's the only always-current source.
    final repository = ref.read(authRepositoryProvider);
    await service.connect(() async {
      final stored = await repository.getStoredUser();
      return stored?.token ?? '';
    });
  } else {
    await service.disconnect();
  }
});
