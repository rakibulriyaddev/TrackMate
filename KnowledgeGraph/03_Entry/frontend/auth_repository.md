---
title: auth_repository.dart
type: file
dart_path: lib/features/auth/data/auth_repository.dart
---

# auth_repository.dart

## Purpose

The single source of truth for authentication state on disk. Orchestrates OAuth sign-in, persists tokens in `FlutterSecureStorage`, and wires the 401 interceptor to the silent refresh flow.

## Key Class

**`AuthRepository`**

### Constructor

```dart
AuthRepository({
  required AuthApiClient apiClient,
  required OAuthProvider oauthProvider,
  FlutterSecureStorage? secureStorage,
})
```

Takes an `OAuthProvider` (e.g. `GoogleSignInProvider`) in addition to the API client. Immediately calls `apiClient.setupRefreshInterceptor` and `apiClient.setupErrorInterceptor` to activate global error reporting.

### Public Methods

| Method | Description |
|--------|-------------|
| `getStoredUser()` | Reads 4 storage keys; returns `AuthUser` if all present, `null` otherwise. Also calls `setAuthToken`. |
| `signInWithOAuth(OAuthProvider provider)` | Calls `provider.getIdToken()` → `_apiClient.signInWithOAuth()` → `_handleAuthResponse()` → returns `AuthUser` |
| `logout()` | Calls `_oauthProvider.signOut()`, then clears storage and removes auth header |

`register` and `login` methods were removed when the app migrated to OAuth-only authentication.

### Private Methods

| Method | Description |
|--------|-------------|
| `_performRefresh()` | Reads refresh token from storage → `POST /api/auth/refresh` → stores new tokens → returns new access token |
| `_clearStoredTokens()` | Deletes all 4 secure storage keys |
| `_handleAuthResponse(data)` | `async` — extracts tokens (case-insensitive), decodes `UserId` and `Username` claims from JWT, `await`s `_storeUser`, sets header, returns `AuthUser` |
| `_extractClaimFromJwt(token, claim)` | Base64-decodes the JWT payload and reads a named claim |
| `_pickString(map, keys)` | Tries multiple key casings since backend may serialize `accessToken` or `AccessToken` |

## Notes

JWT claims are decoded locally to avoid an extra network round-trip. Signature verification is not performed client-side — trust is handled server-side.

`refreshSession()` (public wrapper around `_performRefresh()`, used to rebuild an `AuthUser` from storage after a manual refresh) was removed — its only caller was `AuthNotifier.build()`'s own expiry-check-and-refresh, which is gone now that [[../../_Shared/frontend/app_version_service|app_version_service]]'s `fetchStartupInfo()` is the single place that decision gets made on cold start (see [[auth_provider]]). `_performRefresh()` itself stays — still wired to the 401 interceptor for mid-session token refresh.

## Dependencies

- [[auth_api_client]] — HTTP calls
- [[oauth_provider]] — abstract contract; concrete instance passed in at construction
- [[auth_user]] — `AuthUser` value object
- [[api_constants]] — storage key constants
- [[app]] — imports `scaffoldMessengerKey` for the global error interceptor
