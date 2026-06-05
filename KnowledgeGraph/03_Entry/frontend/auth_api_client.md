---
title: auth_api_client.dart
type: file
dart_path: lib/features/auth/data/auth_api_client.dart
---

# auth_api_client.dart

## Purpose

Thin Dio-based HTTP client for the auth API. Owns the JWT authorization header and the 401 auto-refresh interceptor. All other API clients share its underlying Dio instance via `authApiClientProvider.dio`.

## Key Class

**`AuthApiClient`**

### Constructor

```dart
AuthApiClient({String? baseUrl})
```

Creates a `Dio` with `baseUrl` (defaults to `ApiConstants.baseUrl`). Sets JSON `Content-Type` and `Accept` headers.

### Key Methods

| Method | HTTP | Description |
|--------|------|-------------|
| `setAuthToken(token)` | — | Sets `Authorization: Bearer {token}` on the Dio instance |
| `clearAuthToken()` | — | Removes the authorization header |
| `setupRefreshInterceptor(...)` | — | Adds an `InterceptorsWrapper` that catches 401 responses and silently refreshes |
| `setupErrorInterceptor(messengerKey)` | — | Adds an interceptor that shows a SnackBar for every non-2xx, non-401, non-silent error |
| `signInWithOAuth(provider, idToken)` | `POST /api/auth/signin/oauth` | Returns raw `Map<String, dynamic>` |
| `refresh(refreshToken)` | `POST /api/auth/refresh` | Uses a **separate** `_refreshDio` to avoid interceptor loop |

`register` and `login` methods were removed when the app migrated to OAuth-only authentication.

### 401 Interceptor Logic

```
Request gets 401
  └─ not a refresh endpoint and not already refreshing?
       ├─ call onRefresh() → get new access token
       │    └─ retry original request with new token
       └─ onRefresh fails → await onRefreshFailed() (force logout)
```

`_isRefreshing` flag prevents concurrent refresh races. `onRefreshFailed` is typed as `Future<void> Function()` and is awaited before `handler.next(error)` so token clearing fully completes before the error propagates.

### Error Interceptor Logic

```
Request fails (non-2xx)
  └─ request.extra['silent'] == true?  → pass through (no SnackBar)
  └─ statusCode == 401?                → pass through (handled by refresh interceptor)
  └─ otherwise → getUserFriendlyErrorMessage(error) → show SnackBar via messengerKey
```

Requests opt out of the SnackBar by setting `Options(extra: {'silent': true})`.

## Notes

`_refreshDio` is a separate `Dio` instance that bypasses the interceptor. Without it, a 401 on the refresh endpoint itself would trigger another refresh, causing an infinite loop.

## Dependencies

- [[api_constants]] — endpoint paths
- [[error_utils]] — `getUserFriendlyErrorMessage` used in `setupErrorInterceptor`
- Exposes `dio` getter used by [[social_api_client]] and [[chat_api_client]]
- Wired up by [[auth_repository]] which calls both `setupRefreshInterceptor` and `setupErrorInterceptor`
