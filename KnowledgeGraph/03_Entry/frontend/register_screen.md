---
title: register_screen.dart
type: file
dart_path: lib/features/auth/presentation/screens/register_screen.dart
---

# register_screen.dart

## Purpose

Account creation form. Collects full name, username, and password; validates; calls `authStateProvider.notifier.register()`; navigates to home on success.

## Key Classes

- **`RegisterScreen`** (`ConsumerStatefulWidget`) — route: `/register`
- **`_RegisterScreenState`** — owns 3 text controllers, form key, and fade+slide animation.
- **`_PrimaryButton`** — local copy of the styled button with loading indicator (same pattern as `login_screen.dart`).

## Key Method: `_submit()`

Mirrors `LoginScreen._submit()` but calls `register(fullName, username, password)`. Errors are surfaced automatically by the global error interceptor — no local error handling.

## UI Structure

```
Scaffold
  └─ SafeArea > FadeTransition > SlideTransition
       ├─ _buildHeader()    — same icon/title as LoginScreen
       ├─ _buildFormCard()
       │    ├─ Row: AuthTextField(FullName) + AuthTextField(Username)
       │    ├─ AuthTextField(Password, obscure)
       │    ├─ "At least 8 characters" hint text
       │    ├─ "By registering you agree to our Terms" divider
       │    └─ _PrimaryButton "Create Account"
       └─ _buildLoginRow() — "Already have an account? Sign In"
```

## Dependencies

- [[../providers/auth_provider]] — `authStateProvider`
- [[../widgets/auth_text_field]] — `AuthTextField`
- [[../../../../core/utils/validators]] — `isValidName`, `isValidUsername`, `isValidPassword`
- [[auth_routes]] — `AuthRoutes.login`, `AuthRoutes.home`
