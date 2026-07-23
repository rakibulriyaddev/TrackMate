---
title: signal_r_provider.dart
type: file
dart_path: lib/core/providers/signal_r_provider.dart
---

# signal_r_provider.dart

## Purpose

Riverpod provider declarations that make `SignalRService` available app-wide and tie its lifecycle to the authenticated user's state. `HomeScreen` reads `signalRConnectionProvider` on `initState` to trigger the connection; the service then remains alive for the app's lifetime.

## Providers

| Provider | Type | Description |
|----------|------|-------------|
| `signalRServiceProvider` | `Provider<SignalRService>` | Singleton `SignalRService` instance. Calls `service.disconnect()` on dispose (when the `ProviderScope` is destroyed). |
| `signalRConnectionProvider` | `FutureProvider<void>` | Watches `authStateProvider`. Connects the hub when a user is logged in, disconnects when they log out. Re-evaluated whenever auth state changes. |

## Data Flow / Sequence

```
HomeScreen.initState
    └─ ref.read(signalRConnectionProvider)   ← triggers evaluation

signalRConnectionProvider (FutureProvider)
    ↓ user = ref.watch(authStateProvider).valueOrNull
    ├─ user != null → service.connect(getToken)
    │     where getToken = () async => (await authRepository.getStoredUser())?.token
    └─ user == null → service.disconnect()
```

## Notes

- `signalRConnectionProvider` uses `ref.watch(authStateProvider)` so it automatically re-runs on login/logout without any manual wiring.
- The token getter passed to `connect()` reads from **secure storage via `authRepositoryProvider.getStoredUser()`, not from `authStateProvider`**. This is deliberate: `authStateProvider`'s `AsyncNotifier.build()` only runs once (at boot, or after login/logout) — the Dio 401 interceptor's silent token refresh ([[../../features/auth/data/auth_repository|auth_repository.dart]]'s `_performRefresh`) writes rotated tokens straight to secure storage and never touches `authStateProvider`'s in-memory state. Reading `authStateProvider.valueOrNull?.token` at reconnect time would silently keep re-sending the token that was current at app boot, long after it expired. Storage is the only always-current source.
- `signalRServiceProvider` uses `ref.onDispose` to cleanly close the WebSocket when the app disposes the provider scope (e.g. in tests).

## Dependencies

- [[../../features/auth/presentation/providers/auth_provider]] — `authStateProvider`, `authRepositoryProvider`
- [[../services/signal_r_service]] — `SignalRService`
