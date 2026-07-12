---
title: app.dart
type: file
dart_path: lib/app.dart
---

# app.dart

## Purpose

The root `MaterialApp.router` widget. Wires together the GoRouter and the app theme. Acts as the single point where routing and theming are composed.

## Key Classes / Functions

- **`scaffoldMessengerKey`** — module-level `GlobalKey<ScaffoldMessengerState>` passed into `MaterialApp.router` and referenced by the error interceptor to show global SnackBars without a `BuildContext`
- **`App`** (`ConsumerWidget`) — Watches `goRouterProvider` to get the configured `GoRouter` instance, then renders `MaterialApp.router` with `AppTheme.lightTheme`, the router, and `scaffoldMessengerKey`.

## Dependencies

- [[app_router]] — provides `goRouterProvider`
- [[app_theme]] — provides `AppTheme.lightTheme`
- Used by [[auth_repository]] — imports `scaffoldMessengerKey` to wire the global error interceptor

## Data Flow

```
goRouterProvider (Riverpod) → GoRouter instance
AppTheme.lightTheme         → ThemeData
scaffoldMessengerKey        → GlobalKey (SnackBar bridge)
     ↓
MaterialApp.router(scaffoldMessengerKey, theme, routerConfig)
```

## Notes

`App` is a `ConsumerWidget` (not `StatelessWidget`) only because it needs to `ref.watch(goRouterProvider)`. The router rebuilds automatically when `authStateProvider` changes (login/logout), handled inside `app_router.dart`. `scaffoldMessengerKey` is declared at module level (not inside the widget) so it can be imported by data-layer classes like `AuthRepository`.

`App` no longer renders [[update_dialog|update_dialog]]'s `UpdateOverlay` itself — that moved up to [[../../01_Startup/frontend/main|main.dart]]'s `RootApp`, which wraps *every* startup phase (splash, location gate, startup gate, and this widget) in one persistent `MaterialApp`, so the overlay can appear as early as the splash screen instead of only after `App` mounts. See [[../Release|Release]] for why.
