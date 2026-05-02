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
    ├─ user != null → service.connect(user.token)
    └─ user == null → service.disconnect()
```

## Notes

- `signalRConnectionProvider` uses `ref.watch(authStateProvider)` so it automatically re-runs on login/logout without any manual wiring.
- `signalRServiceProvider` uses `ref.onDispose` to cleanly close the WebSocket when the app disposes the provider scope (e.g. in tests).

## Dependencies

- [[../../features/auth/presentation/providers/auth_provider]] — `authStateProvider`
- [[../services/signal_r_service]] — `SignalRService`
