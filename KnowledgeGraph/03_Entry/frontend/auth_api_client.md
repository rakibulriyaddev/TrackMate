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
| `setupRefreshInterceptor(...)` | — | Adds an `InterceptorsWrapper` that catches 401 responses |
| `register(fullName, username, password)` | `POST /api/auth/register/…` | Returns raw `Map<String, dynamic>` |
| `login(username, password)` | `POST /api/auth/login/…` | Returns raw `Map<String, dynamic>` |
| `refresh(refreshToken)` | `POST /api/auth/refresh` | Uses a **separate** `_refreshDio` to avoid interceptor loop |

### 401 Interceptor Logic

```
Request gets 401
  └─ not a refresh endpoint and not already refreshing?
       ├─ call onRefresh() → get new access token
       │    └─ retry original request with new token
       └─ onRefresh fails → call onRefreshFailed() (force logout)
```

`_isRefreshing` flag prevents concurrent refresh races.

## Notes

`_refreshDio` is a separate `Dio` instance that bypasses the interceptor. Without it, a 401 on the refresh endpoint itself would trigger another refresh, causing an infinite loop.

## Dependencies

- [[../../../core/constants/api_constants]] — endpoint paths
- Exposes `dio` getter used by [[../../home/data/social_api_client]] and [[../../chat/data/chat_api_client]]
- Wired up by [[../presentation/providers/auth_provider]]
