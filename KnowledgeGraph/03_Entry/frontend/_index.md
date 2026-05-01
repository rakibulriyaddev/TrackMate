---
title: 03_Entry/frontend/
type: index
---

# 03_Entry / frontend

Login and registration screens plus the auth state management layer. All files in this folder are self-contained — no other feature depends on them directly.

## Files

| Name | Layer | Purpose |
|------|-------|---------|
| [[auth_routes]] | — | Route constants for `/login` and `/register` |
| [[auth_api_client]] | Data | Dio HTTP client for `POST /api/auth/*`; holds the shared Dio instance |
| [[auth_repository]] | Data | Persists tokens to `FlutterSecureStorage`; handles silent refresh on 401 |
| [[auth_user]] | Domain | Immutable value object: `userId`, `username`, `token`, `refreshToken` |
| [[auth_provider]] | Presentation | `AuthNotifier` (StateNotifier) — login, register, logout actions |
| [[login_screen]] | Presentation | Login form; delegates to `AuthNotifier.login()` |
| [[register_screen]] | Presentation | Registration form; delegates to `AuthNotifier.register()` |
| [[auth_text_field]] | Presentation | Reusable styled text field used by both auth screens |

## Data Flow
```
LoginScreen / RegisterScreen
    ↓  calls
AuthNotifier (auth_provider)
    ↓  calls
AuthRepository
    ├─ AuthApiClient → POST /api/auth/login (or /register)
    └─ FlutterSecureStorage ← persists token + refreshToken

On 401 anywhere in the app:
AuthRepository.refreshToken()
    → AuthApiClient → POST /api/auth/refresh
    → store new tokens → retry original request
```

## Dependencies
- [[_Shared/frontend/api_constants|api_constants]] — base URL + endpoint paths
- [[_Shared/frontend/app_router|app_router]] — GoRouter watches `authStateProvider` to redirect after login
- [[_Shared/frontend/validators|validators]] — form field validation
