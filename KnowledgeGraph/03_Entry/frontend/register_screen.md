---
title: register_screen.dart
type: file
dart_path: lib/features/auth/presentation/screens/register_screen.dart
---

# register_screen.dart

## Purpose

Account-creation screen. Previously a full name/username/password form; now mirrors `login_screen.dart` with a single "Continue with Google" button. OAuth sign-in creates the account automatically on first use — no separate registration step is needed.

## Key Classes

- **`RegisterScreen`** (`ConsumerStatefulWidget`) — route: `/register`
- **`_RegisterScreenState`** — owns a fade+slide animation controller that plays on mount.
- **`_GoogleSignInButton`** — same pattern as in `login_screen.dart` (local copy in this file).

## Key Method: `_handleGoogleSignIn()`

Identical to `LoginScreen._handleGoogleSignIn()` — calls `signInWithOAuth(googleSignInProviderInstance)` and redirects to home on success.

## UI Structure

```
Scaffold
  └─ SafeArea > FadeTransition > SlideTransition > SingleChildScrollView
       ├─ _buildHeader()   — icon badge + "TrackMate" title + "Create your account"
       ├─ _buildCard()     — white card with _GoogleSignInButton
       └─ _buildLoginRow() — "Already have an account? Sign In"
```

## Dependencies

- [[auth_provider]] — `authStateProvider`, `googleSignInProviderInstance`
- [[auth_routes]] — `AuthRoutes.login`, `AuthRoutes.home`
