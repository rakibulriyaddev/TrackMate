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

Just returns `AuthRepository.getStoredUser()`. That's it — no expiry check, no refresh attempt.

This used to also decode the JWT's `exp` claim (`_isTokenExpired`) and, if expired, attempt a silent `refreshSession()`, treating a failed refresh as logged-out. That logic is gone: [[../../_Shared/frontend/app_version_service|app_version_service]]'s `fetchStartupInfo()` now does exactly this same validate-or-refresh check server-side, once, from [[../../01_Startup/frontend/splash_screen|splash_screen]], *before* `App()` (and therefore this provider's first `build()`) ever mounts — see [[../../_Shared/backend/AppController|AppController]]'s `POST /api/app/authenticate`. Keeping both checks meant two independent, un-coordinated decisions raced each other on cold start: splash would set `initialRouteProvider` to `login` (its own raw-token check saw the expired JWT and didn't know to refresh), while this provider's silent refresh — slower, a real network round trip — resolved afterward and flipped the router to home. That gap was a visible login-screen flash before landing on home for an already-valid session. Now there's exactly one place this gets decided, so by the time anything reads `authStateProvider`, storage already reflects the final answer.

### Actions

| Method | Description |
|--------|-------------|
| `signInWithOAuth(OAuthProvider provider)` | Sets state to `AsyncLoading`, calls `AuthRepository.signInWithOAuth(provider)`, wraps in `AsyncValue.guard` |
| `logout()` | Calls `AuthRepository.logout()`, sets state to `AsyncData(null)` — GoRouter redirect fires |

`register` and `login` actions were removed when the app migrated to OAuth-only authentication.

## Dependencies

- [[auth_api_client]] — `AuthApiClient`
- [[auth_repository]] — `AuthRepository`
- [[auth_user]] — `AuthUser`
- [[oauth_provider]] — `OAuthProvider` abstract type
- [[google_sign_in_provider]] — `GoogleSignInProvider` concrete implementation
- Watched by [[app_router]] to trigger route redirects
