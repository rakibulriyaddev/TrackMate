---
title: auth_routes.dart
type: file
dart_path: lib/features/auth/auth_routes.dart
---

# auth_routes.dart

## Purpose

Namespace for auth route path constants. Prevents magic strings from being spread across the codebase.

## Constants

| Constant | Value | Screen |
|----------|-------|--------|
| `AuthRoutes.login` | `/login` | [[presentation/screens/login_screen\|LoginScreen]] |
| `AuthRoutes.home` | `/` | [[../home/presentation/screens/home_screen\|HomeScreen]] |

`AuthRoutes.register` was removed along with `/register` and `RegisterScreen` — see [[presentation/screens/register_screen|register_screen]].

## Dependencies

- Referenced by [[../../core/router/app_router]], [[presentation/screens/login_screen]], [[../../01_Startup/frontend/splash_screen|splash_screen]] (sets the router's initial route to `home` or `login`)
