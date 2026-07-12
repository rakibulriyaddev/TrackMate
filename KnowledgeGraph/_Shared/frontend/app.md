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
- **`App`** (`ConsumerWidget`) — Watches `goRouterProvider` to get the configured `GoRouter` instance, then renders `MaterialApp.router` with `AppTheme.lightTheme`, the router, and `scaffoldMessengerKey`. Its `builder` wraps the routed content in a `Stack` with [[update_dialog|update_dialog]]'s `UpdateOverlay` on top — see that note for why the update prompt is rendered this way instead of as a pushed route.

## Dependencies

- [[app_router]] — provides `goRouterProvider`
- [[app_theme]] — provides `AppTheme.lightTheme`
- [[update_dialog]] — `UpdateOverlay`, rendered via `builder`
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
