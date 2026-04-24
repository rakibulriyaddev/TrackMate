---
title: features/auth/
type: index
---

# features/auth/

Handles user registration, login, JWT token storage, silent token refresh, and auth state management.

## Files

| File | Layer | Purpose |
|------|-------|---------|
| [[auth_routes]] | — | Route path constants (`/login`, `/register`, `/`) |
| [[data/auth_api_client\|data/auth_api_client]] | Data | Dio HTTP client for auth endpoints + 401 interceptor |
| [[data/auth_repository\|data/auth_repository]] | Data | Business logic: login, register, logout, token refresh, secure storage |
| [[domain/models/auth_user\|domain/models/auth_user]] | Domain | `AuthUser` value object |
| [[presentation/providers/auth_provider\|presentation/providers/auth_provider]] | Presentation | Riverpod providers + `AuthNotifier` |
| [[presentation/screens/login_screen\|presentation/screens/login_screen]] | Presentation | Login form UI |
| [[presentation/screens/register_screen\|presentation/screens/register_screen]] | Presentation | Registration form UI |
| [[presentation/widgets/auth_text_field\|presentation/widgets/auth_text_field]] | Presentation | Styled text field reused in both forms |

## Data Flow

```
LoginScreen / RegisterScreen
  → authStateProvider.notifier.login() / .register()
  → AuthRepository.login() / .register()
  → AuthApiClient.login() / .register()
  → POST /api/auth/login (or /register)
  ← JWT tokens → stored in FlutterSecureStorage
  ← AuthUser returned → authStateProvider updated
  → GoRouter redirect fires → HomeScreen
```
