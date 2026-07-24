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
| `getStoredUser()` | Reads 4 storage keys. Only `token`/`refreshToken` are load-bearing — `null` only if either of those is missing. `displayName`/`userId` fall back to decoding the token's own JWT claims (`Username`/`UserId`) if their storage key is missing, instead of nulling out the whole user. Also calls `setAuthToken`. |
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

**Real incident**: `getStoredUser()` used to require all 4 storage keys non-null. On one device, `displayName`/`userId` had gone missing (partial write or pre-upgrade schema) while `token`/`refreshToken` stayed valid — REST kept working (Dio only needs the token, set independently at splash via `AppVersionService.fetchStartupInfo`), but `authStateProvider.valueOrNull` resolved null, so anything gated on it — notably [[../../_Shared/frontend/signal_r_service|signal_r_service.dart]]'s hub connect via [[signal_r_provider]] — silently never even attempted a connection, with no recovery short of reinstalling. Fixed by only requiring `token`+`refreshToken` and re-deriving the display fields from the token's own claims via the existing `_extractClaimFromJwt` helper — self-heals on next app open instead of needing a clean reinstall.

`refreshSession()` (public wrapper around `_performRefresh()`, used to rebuild an `AuthUser` from storage after a manual refresh) was removed — its only caller was `AuthNotifier.build()`'s own expiry-check-and-refresh, which is gone now that [[../../_Shared/frontend/app_version_service|app_version_service]]'s `fetchStartupInfo()` is the single place that decision gets made on cold start (see [[auth_provider]]). `_performRefresh()` itself stays — still wired to the 401 interceptor for mid-session token refresh.

## Dependencies

- [[auth_api_client]] — HTTP calls
- [[oauth_provider]] — abstract contract; concrete instance passed in at construction
- [[auth_user]] — `AuthUser` value object
- [[api_constants]] — storage key constants
- [[app]] — imports `scaffoldMessengerKey` for the global error interceptor
