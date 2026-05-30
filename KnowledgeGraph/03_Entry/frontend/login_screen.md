---
title: login_screen.dart
type: file
dart_path: lib/features/auth/presentation/screens/login_screen.dart
---

# login_screen.dart

## Purpose

Sign-in screen. Previously a username/password form; now displays a single "Continue with Google" button. Delegates to `authStateProvider.notifier.signInWithOAuth()` and navigates to home on success.

## Key Classes

- **`LoginScreen`** (`ConsumerStatefulWidget`) — route: `/login`
- **`_LoginScreenState`** — owns a fade+slide animation controller that plays on mount.
- **`_GoogleSignInButton`** — private stateless widget with a loading spinner and a custom `_GoogleLogoPainter`.

## Key Method: `_handleGoogleSignIn()`

```
authStateProvider.notifier.signInWithOAuth(googleSignInProviderInstance)
  → read state
    ├─ hasValue && value != null → context.go(AuthRoutes.home)
    └─ error → surfaced automatically by global error interceptor
```

## UI Structure

```
Scaffold
  └─ SafeArea > FadeTransition > SlideTransition > SingleChildScrollView
       ├─ _buildHeader()      — icon badge + "TrackMate" title + "Sign in to your account"
       ├─ _buildCard()        — white card with _GoogleSignInButton
       └─ _buildRegisterRow() — "Don't have an account? Register"
```

## Notes

The `_GoogleLogoPainter` custom-paints the Google logo using four arc segments (G-brand colours) — avoids a third-party asset dependency.

## Dependencies

- [[auth_provider]] — `authStateProvider`, `googleSignInProviderInstance`
- [[auth_routes]] — `AuthRoutes.home`, `AuthRoutes.register`
