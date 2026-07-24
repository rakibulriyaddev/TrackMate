import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../features/auth/presentation/providers/auth_provider.dart';
import '../services/push_notification_service.dart';

/// Singleton push notification service — lives for the lifetime of the app.
/// Reuses the same authenticated Dio instance as every other API client.
final pushNotificationServiceProvider = Provider<PushNotificationService>((ref) {
  final dio = ref.watch(authApiClientProvider).dio;

  final service = PushNotificationService(dio);
  ref.onDispose(service.dispose);
  return service;
});

/// Watches auth state and registers/unregisters the device token
/// automatically — mirrors signalRConnectionProvider's lifecycle. Read this
/// provider from HomeScreen to activate it.
final pushRegistrationProvider = FutureProvider<void>((ref) async {
  final user = ref.watch(authStateProvider).valueOrNull;
  final service = ref.read(pushNotificationServiceProvider);
  if (user != null) {
    service.registerForUser();
  }
});
