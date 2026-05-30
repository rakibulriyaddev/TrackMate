---
title: auth_provider.dart
type: file
dart_path: lib/features/auth/presentation/providers/auth_provider.dart
---

# auth_provider.dart

## Purpose

Riverpod provider layer for authentication. Exposes `authStateProvider` which holds the current `AuthUser?` and drives OAuth sign-in and logout. Also declares the two infrastructure providers shared across the app.

## Providers

| Provider | Type | Description |
|----------|------|-------------|
| `googleSignInProviderInstance` | `GoogleSignInProvider` | Single shared `GoogleSignInProvider` instance |
| `authApiClientProvider` | `Provider<AuthApiClient>` | Single `AuthApiClient` instance — shared Dio used by social/chat clients |
| `authRepositoryProvider` | `Provider<AuthRepository>` | Single `AuthRepository` wired to `googleSignInProviderInstance` |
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
| `signInWithOAuth(OAuthProvider provider)` | Sets state to `AsyncLoading`, calls `AuthRepository.signInWithOAuth(provider)`, wraps in `AsyncValue.guard` |
| `logout()` | Calls `AuthRepository.logout()`, sets state to `AsyncData(null)` — GoRouter redirect fires |

`register` and `login` actions were removed when the app migrated to OAuth-only authentication.

### `_isTokenExpired(token)` — local JWT check

Decodes the JWT payload (base64), reads the `exp` Unix timestamp, and compares to `DateTime.now().toUtc()`. Used on app start to avoid making an API call with an already-expired token.

## Dependencies

- [[auth_api_client]] — `AuthApiClient`
- [[auth_repository]] — `AuthRepository`
- [[auth_user]] — `AuthUser`
- [[oauth_provider]] — `OAuthProvider` abstract type
- [[google_sign_in_provider]] — `GoogleSignInProvider` concrete implementation
- Watched by [[app_router]] to trigger route redirects
