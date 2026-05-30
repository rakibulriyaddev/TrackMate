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

`serverClientId` is read from the compile-time environment variable `GOOGLE_SERVER_CLIENT_ID` (default: empty string). This must be set to the **Web OAuth 2.0 Client ID** from Google Cloud Console — Android requires `serverClientId` to be present in order to obtain an `idToken`.

Pass it at build time:
```
flutter build apk --dart-define=GOOGLE_SERVER_CLIENT_ID=<your-web-client-id>
```

## Notes

A single shared instance (`googleSignInProviderInstance`) is created in [[auth_provider]] and reused across the app to avoid re-initialising the SDK.

## Dependencies

- [[oauth_provider]] — abstract base
- Instantiated in [[auth_provider]]
- Consumed by [[auth_repository]]
