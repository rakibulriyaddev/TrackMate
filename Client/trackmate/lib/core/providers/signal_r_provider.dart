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
    await service.connect(user.token);
  } else {
    await service.disconnect();
  }
});
