---
title: app.dart
type: file
dart_path: lib/app.dart
---

# app.dart

## Purpose

The root `MaterialApp.router` widget. Wires together the GoRouter and the app theme. Acts as the single point where routing and theming are composed.

## Key Classes

- **`App`** (`ConsumerWidget`) — Watches `goRouterProvider` to get the configured `GoRouter` instance, then renders `MaterialApp.router` with `AppTheme.lightTheme` and the router.

## Dependencies

- [[core/router/app_router]] — provides `goRouterProvider`
- [[core/theme/app_theme]] — provides `AppTheme.lightTheme`

## Data Flow

```
goRouterProvider (Riverpod) → GoRouter instance
AppTheme.lightTheme         → ThemeData
     ↓
MaterialApp.router(theme, routerConfig)
```

## Notes

`App` is a `ConsumerWidget` (not `StatelessWidget`) only because it needs to `ref.watch(goRouterProvider)`. The router rebuilds automatically when `authStateProvider` changes (login/logout), handled inside `app_router.dart`.
