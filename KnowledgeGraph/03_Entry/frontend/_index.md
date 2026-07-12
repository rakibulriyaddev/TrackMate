---
title: 03_Entry/frontend/
type: index
---

# 03_Entry / frontend

The login screen plus the auth state management layer. Sign-in is a single Google sign-in button — the username/password form was removed when the app migrated to OAuth-only authentication, and the separate registration screen/route was later removed too since OAuth sign-in creates the account automatically on first use (see [[register_screen]] — kept as a historical note, the file itself is deleted).

## Files

| Name | Layer | Purpose |
|------|-------|---------|
| [[auth_routes]] | — | Route constants for `/login` and `/` (home) |
| [[oauth_provider]] | Data | Abstract `OAuthProvider` contract (`providerName`, `getIdToken`, `signOut`) |
| [[google_sign_in_provider]] | Data | `GoogleSignInProvider` — wraps `google_sign_in`, obtains id_token |
| [[auth_api_client]] | Data | Dio HTTP client for `POST /api/auth/signin/oauth` and `/refresh`; holds the shared Dio instance |
| [[auth_repository]] | Data | Persists tokens to `FlutterSecureStorage`; handles silent refresh on 401 |
| [[auth_user]] | Domain | Immutable value object: `userId`, `displayName`, `token`, `refreshToken` |
| [[auth_provider]] | Presentation | `AuthNotifier` — `signInWithOAuth`, `logout` actions |
| [[login_screen]] | Presentation | "Continue with Google" button; delegates to `AuthNotifier.signInWithOAuth()` — sole auth entry point |
| [[register_screen]] | — | **Removed.** Was identical to `login_screen` in behavior; kept as a historical note only |
| [[google_sign_in_button]] | Presentation | Shared `OutlinedButton` widget with Google logo and loading state |
| [[auth_text_field]] | Presentation | **Removed** — no longer needed without text-input forms |

## Data Flow

```
LoginScreen
    ↓  calls
AuthNotifier (auth_provider)
    ↓  calls
AuthRepository.signInWithOAuth(provider)
    ├─ OAuthProvider.getIdToken() → native Google sign-in → id_token
    ├─ AuthApiClient → POST /api/auth/signin/oauth
    └─ FlutterSecureStorage ← persists token + refreshToken + displayName + userId

On 401 anywhere in the app:
AuthRepository._performRefresh()
    → AuthApiClient → POST /api/auth/refresh
    → store new tokens → retry original request
```

## Dependencies

- [[api_constants]] — base URL + endpoint paths
- [[app_router]] — GoRouter watches `authStateProvider` to redirect after login
