---
title: app_router.dart
type: file
dart_path: lib/core/router/app_router.dart
---

# app_router.dart

## Purpose

Configures the app's GoRouter with all named routes and an auth-based redirect guard. The router automatically redirects to login when the user is not authenticated and to home when they are.

## Key Providers

- **`initialRouteProvider`** — `StateProvider<String>`, defaults to `AuthRoutes.login`. Set by [[../../01_Startup/frontend/splash_screen|splash_screen]] (from the backend-confirmed `isAuthenticated`) *before* `App()`/this router first mounts, so `GoRouter`'s `initialLocation` reads the correct destination on construction — avoiding a login-screen flash for an already-authenticated user on cold start.
- **`_authRefreshNotifierProvider`** — A `Provider<_AuthRefreshNotifier>` that calls `notifier.refresh()` every time `authStateProvider` changes. This triggers GoRouter's `refreshListenable` so the redirect guard re-evaluates on login/logout.
- **`goRouterProvider`** — The main `Provider<GoRouter>`. This is what `App` watches.

## Routes

| Path | Screen |
|------|--------|
| `/login` | `LoginScreen` |
| `/` | `HomeScreen` |
| `/conversation/:id` | `ConversationScreen` — `extra` carries the `Conversation` object |
| `/add-conversation` | `AddConversationScreen` |
| `/group/:id/manage` | `GroupManageScreen` — `extra` carries the group name `String` |

`/register` was removed along with `RegisterScreen` — the app is OAuth-only, so there was never a distinct registration step; see [[../../03_Entry/frontend/register_screen|register_screen]].

## Redirect Logic

```
auth.isLoading → no redirect (wait)
user != null && on auth route (/login) → redirect to /
user == null && on / or /conversation/* → redirect to /login
```

This redirect guard is the ongoing authority (logout, silent-refresh failure, session expiry mid-use) — `initialRouteProvider` only ever affects the very first frame.

## Dependencies

- [[../../features/auth/presentation/providers/auth_provider]] — `authStateProvider`
- [[../../features/auth/auth_routes]] — route path constants
- [[../../features/home/home_routes]] — route path constants
- [[../../01_Startup/frontend/splash_screen|splash_screen]] — sets `initialRouteProvider`
- All screen files (imports only for builder closures)

## Notes

`_AuthRefreshNotifier` is a thin `ChangeNotifier` with a single `refresh()` method. GoRouter only needs a `Listenable`, so this bridge pattern avoids exposing the Riverpod `AsyncValue` directly to GoRouter.
