---
title: app_router.dart
type: file
dart_path: lib/core/router/app_router.dart
---

# app_router.dart

## Purpose

Configures the app's GoRouter with all named routes and an auth-based redirect guard. The router automatically redirects to login when the user is not authenticated and to home when they are.

## Key Providers

- **`_authRefreshNotifierProvider`** — A `Provider<_AuthRefreshNotifier>` that calls `notifier.refresh()` every time `authStateProvider` changes. This triggers GoRouter's `refreshListenable` so the redirect guard re-evaluates on login/logout.
- **`goRouterProvider`** — The main `Provider<GoRouter>`. This is what `App` watches.

## Routes

| Path | Screen |
|------|--------|
| `/login` | `LoginScreen` |
| `/register` | `RegisterScreen` |
| `/` | `HomeScreen` |
| `/conversation/:id` | `ConversationScreen` — `extra` carries the `Conversation` object |
| `/add-conversation` | `AddConversationScreen` |
| `/group/:id/manage` | `GroupManageScreen` — `extra` carries the group name `String` |

## Redirect Logic

```
auth.isLoading → no redirect (wait)
user != null && on auth route → redirect to /
user == null && on / or /conversation/* → redirect to /login
```

## Dependencies

- [[../../features/auth/presentation/providers/auth_provider]] — `authStateProvider`
- [[../../features/auth/auth_routes]] — route path constants
- [[../../features/home/home_routes]] — route path constants
- All screen files (imports only for builder closures)

## Notes

`_AuthRefreshNotifier` is a thin `ChangeNotifier` with a single `refresh()` method. GoRouter only needs a `Listenable`, so this bridge pattern avoids exposing the Riverpod `AsyncValue` directly to GoRouter.
