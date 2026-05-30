---
title: auth_user.dart
type: file
dart_path: lib/features/auth/domain/models/auth_user.dart
---

# auth_user.dart

## Purpose

Immutable value object representing a currently authenticated user session.

## Key Class

**`AuthUser`** — `const` constructor, all fields final.

## Fields

| Field | Type | Description |
|-------|------|-------------|
| `userId` | `String` | Extracted from the JWT `UserId` claim |
| `displayName` | `String` | User's display name from the OAuth profile (JWT `Username` claim) |
| `token` | `String` | JWT access token (short-lived) |
| `refreshToken` | `String` | Refresh token (long-lived) |

`username` was replaced by `displayName` when the app migrated to OAuth-only authentication.

## Dependencies

- Created by [[auth_repository]]
- Stored in [[auth_provider]] as `AsyncValue<AuthUser?>`
- Read by most screens via `ref.watch(authStateProvider).valueOrNull`
