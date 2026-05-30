---
title: oauth_provider.dart
type: file
dart_path: lib/features/auth/data/oauth/oauth_provider.dart
---

# oauth_provider.dart

## Purpose

Abstract contract every OAuth provider must implement on the Flutter side. Mirrors the backend `IOAuthProvider` but operates on the native SDK layer — the client triggers the native sign-in flow and hands the resulting id_token to the server.

## Key Class

**`OAuthProvider`** (abstract class)

| Member | Type | Description |
|--------|------|-------------|
| `providerName` | `String` (get) | Lowercase provider key matching the backend, e.g. `"google"` |
| `getIdToken()` | `Future<String?>` | Triggers the native sign-in flow; returns the id_token, or `null` if the user cancels |
| `signOut()` | `Future<void>` | Signs out from the native provider SDK |

## Notes

The `null` return from `getIdToken()` is treated as a cancellation by [[auth_repository]] — it throws `Exception('Sign-in cancelled')`.

## Dependencies

- Implemented by [[google_sign_in_provider]]
- Consumed by [[auth_repository]] and [[auth_provider]]
