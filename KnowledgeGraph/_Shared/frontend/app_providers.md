---
title: app_providers.dart
type: file
dart_path: lib/providers/app_providers.dart
---

# app_providers.dart

## Purpose

Provides a `createAppOverrides()` helper that returns a list of Riverpod `Override` objects. Used to inject test doubles for `AuthApiClient` and `AuthRepository` without modifying production provider declarations.

## Function

```dart
List<Override> createAppOverrides({
  AuthApiClient? authApiClient,
  AuthRepository? authRepository,
})
```

Returns an empty list if no overrides are provided. Intended to be passed to `ProviderScope(overrides: ...)` in tests or custom entry points.

## Notes

Not used in the production `main.dart` — the app uses no overrides in production. This is a testing infrastructure file.

## Dependencies

- [[../features/auth/data/auth_api_client]] — `AuthApiClient`, `authApiClientProvider`
- [[../features/auth/data/auth_repository]] — `AuthRepository`, `authRepositoryProvider`
