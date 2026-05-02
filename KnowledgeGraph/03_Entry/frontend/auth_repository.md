---
title: auth_repository.dart
type: file
dart_path: lib/features/auth/data/auth_repository.dart
---

# auth_repository.dart

## Purpose

The single source of truth for authentication state on disk. Orchestrates API calls, persists tokens in `FlutterSecureStorage`, and wires the 401 interceptor to the silent refresh flow.

## Key Class

**`AuthRepository`**

### Constructor

```dart
AuthRepository({required AuthApiClient apiClient, FlutterSecureStorage? secureStorage})
```

Immediately calls `apiClient.setupRefreshInterceptor(onRefresh: _performRefresh, onRefreshFailed: _clearStoredTokens)` and `apiClient.setupErrorInterceptor(scaffoldMessengerKey)` (imported from `app.dart`) to activate global SnackBar error reporting.

### Public Methods

| Method | Description |
|--------|-------------|
| `getStoredUser()` | Reads 4 storage keys; returns `AuthUser` if all present, `null` otherwise. Also calls `setAuthToken`. |
| `register(fullName, username, password)` | Calls API → `_handleAuthResponse` → stores tokens → returns `AuthUser` |
| `login(username, password)` | Same as register but hits login endpoint |
| `logout()` | Clears storage + removes auth header |
| `refreshSession()` | Calls `_performRefresh()` then rebuilds `AuthUser` from storage |

### Private Methods

| Method | Description |
|--------|-------------|
| `_performRefresh()` | Reads refresh token from storage → `POST /api/auth/refresh` → stores new tokens → returns new access token |
| `_clearStoredTokens()` | Deletes all 4 secure storage keys |
| `_handleAuthResponse(data, username)` | Extracts tokens (case-insensitive), decodes userId from JWT, stores, sets header, returns `AuthUser` |
| `_extractUserIdFromJwt(token)` | Base64-decodes the JWT payload and reads the `UserId` claim |
| `_pickString(map, keys)` | Tries multiple key casings since backend may serialize `accessToken` or `AccessToken` |

## Notes

`_extractUserIdFromJwt` decodes the JWT payload locally to avoid an extra network round trip for the user ID. It does **not** verify the signature — trust is handled server-side.

## Dependencies

- [[auth_api_client]] — HTTP calls
- [[auth_user]] — `AuthUser` value object
- [[api_constants]] — storage key constants
- [[app]] — imports `scaffoldMessengerKey` for the global error interceptor
