---
title: google_sign_in_provider.dart
type: file
dart_path: lib/features/auth/data/oauth/google_sign_in_provider.dart
---

# google_sign_in_provider.dart

## Purpose

Implements `OAuthProvider` for Google Sign-In using the `google_sign_in` Flutter package. Wraps `GoogleSignIn`, triggers the native account picker, and returns the Google id_token to [[auth_repository]].

## Key Class

**`GoogleSignInProvider : OAuthProvider`**

| Member | Description |
|--------|-------------|
| `providerName` | `"google"` |
| `getIdToken()` | Calls `_googleSignIn.signIn()` → `account.authentication` → returns `auth.idToken` (null if user cancels) |
| `signOut()` | Delegates to `_googleSignIn.signOut()` |

## Configuration

`serverClientId` is a hardcoded top-level constant `_serverClientId` in the file (Web OAuth 2.0 Client ID, `client_type: 3` in `google-services.json`). Android requires `serverClientId` to be present in order to obtain an `idToken`; without it, Google returns `null` for `auth.idToken`.

The same Web client ID must be set as `Google:WebClientId` in [[appsettings]] on the backend so [[GoogleOAuthProvider]] can validate the `aud` claim of the token.

## Notes

A single shared instance (`googleSignInProviderInstance`) is created in [[auth_provider]] and reused across the app to avoid re-initialising the SDK.

## Dependencies

- [[oauth_provider]] — abstract base
- Instantiated in [[auth_provider]]
- Consumed by [[auth_repository]]
- Paired with [[appsettings]] `Google:WebClientId` on the backend
