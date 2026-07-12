---
title: register_screen.dart
type: file
dart_path: lib/features/auth/presentation/screens/register_screen.dart
---

# register_screen.dart

## Status: removed

**This file was deleted.** It was already just `login_screen.dart` with different copy (no unique form fields, no distinct API call) — since the app is OAuth-only, sign-in and sign-up were always the same `signInWithOAuth()` call, so a separate registration screen and `/register` route added a maintenance duplicate without adding capability. `AuthRoutes.register` (see [[auth_routes]]) and the `/register` `GoRoute` (see [[../../_Shared/frontend/app_router|app_router]]) were removed at the same time, along with the "Don't have an account? Register" link on [[login_screen]].

Note kept per KG convention (never delete a note, only update it) — this is now a historical record, not a description of live code.

## What it used to be

Account-creation screen mirroring `login_screen.dart` with a single "Continue with Google" button (`RegisterScreen`, `ConsumerStatefulWidget`, route `/register`). `_handleGoogleSignIn()` was identical to `LoginScreen`'s — OAuth sign-in creates the account automatically on first use, so the screen never did anything `LoginScreen` couldn't already do.

## Dependencies (historical)

- [[auth_provider]] — `authStateProvider`, `googleSignInProviderInstance`
- [[auth_routes]] — `AuthRoutes.login`, `AuthRoutes.home`
- [[google_sign_in_button]] — shared Google sign-in button widget
