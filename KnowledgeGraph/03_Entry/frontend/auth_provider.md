---
title: auth_provider.dart
type: file
dart_path: lib/features/auth/presentation/providers/auth_provider.dart
---

# auth_provider.dart

## Purpose

Riverpod provider layer for authentication. Exposes `authStateProvider` which holds the current `AuthUser?` and drives login, register, and logout actions. Also declares the two infrastructure providers that the rest of the app shares.

## Providers

| Provider | Type | Description |
|----------|------|-------------|
| `authApiClientProvider` | `Provider<AuthApiClient>` | Single `AuthApiClient` instance — shared Dio used by social/chat clients |
| `authRepositoryProvider` | `Provider<AuthRepository>` | Single `AuthRepository` instance |
| `authStateProvider` | `AsyncNotifierProvider<AuthNotifier, AuthUser?>` | Current auth state. `null` = not logged in. `AsyncLoading` = in-progress. |

## AuthNotifier

Extends `AsyncNotifier<AuthUser?>`.

### `build()` — startup hydration

1. Reads stored user from `AuthRepository.getStoredUser()`.
2. If a user is found but their JWT is **expired** (`_isTokenExpired(token)`), attempts a silent `refreshSession()`.
3. Returns `null` if no stored user or if refresh fails (causing GoRouter to redirect to login).

### Actions

| Method | Description |
|--------|-------------|
| `register(fullName, username, password)` | Sets state to `AsyncLoading`, then calls `AuthRepository.register()`, wraps in `AsyncValue.guard` |
| `login(username, password)` | Same pattern for login |
| `logout()` | Calls `AuthRepository.logout()`, sets state to `AsyncData(null)` — GoRouter redirect fires |

### `_isTokenExpired(token)` — local JWT check

Decodes the JWT payload (base64), reads the `exp` Unix timestamp, and compares to `DateTime.now().toUtc()`. Used on app start to avoid making an API call with an already-expired token.

## Dependencies

- [[../../data/auth_api_client]] — `AuthApiClient`
- [[../../data/auth_repository]] — `AuthRepository`
- [[../../domain/models/auth_user]] — `AuthUser`
- Watched by [[../../../../core/router/app_router]] to trigger route redirects
