---
title: login_screen.dart
type: file
dart_path: lib/features/auth/presentation/screens/login_screen.dart
---

# login_screen.dart

## Purpose

Sign-in form screen. Validates username and password, calls `authStateProvider.notifier.login()`, handles error display, and navigates to home on success.

## Key Classes

- **`LoginScreen`** (`ConsumerStatefulWidget`) — route: `/login`
- **`_LoginScreenState`** — owns form key, text controllers, and a fade+slide animation controller that plays on mount.
- **`_PrimaryButton`** — private stateless button with loading spinner state.

## Key Method: `_submit()`

```
validate form fields
  → authStateProvider.notifier.login(username, password)
  → read state
    ├─ hasValue && value != null → context.go(AuthRoutes.home)
    └─ hasError → getUserFriendlyErrorMessage() → SnackBar
```

## UI Structure

```
Scaffold
  └─ SafeArea > FadeTransition > SlideTransition > SingleChildScrollView
       ├─ _buildHeader()     — icon badge + "TrackMate" title + subtitle
       ├─ _buildFormCard()   — white card with Form
       │    ├─ AuthTextField (username)
       │    ├─ AuthTextField (password, obscure)
       │    ├─ "Forgot password?" TextButton (no-op)
       │    └─ _PrimaryButton "Sign In"
       └─ _buildRegisterRow() — "Don't have an account? Register"
```

## Dependencies

- [[../providers/auth_provider]] — `authStateProvider`
- [[../widgets/auth_text_field]] — `AuthTextField`
- [[../../../../core/utils/validators]] — `isValidUsername`, `isValidPassword`
- [[../../../../core/utils/error_utils]] — `getUserFriendlyErrorMessage`
- [[../../auth_routes]] — `AuthRoutes.home`, `AuthRoutes.register`
