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
| `username` | `String` | Username used for login |
| `token` | `String` | JWT access token (short-lived) |
| `refreshToken` | `String` | Refresh token (long-lived) |

## Notes

`AuthUser` does not contain `fullName` or `email` — those are not returned by the login/register endpoints and are not needed by the client beyond registration input.

## Dependencies

- Created by [[../../../data/auth_repository]]
- Stored in [[../../../presentation/providers/auth_provider]] as `AsyncValue<AuthUser?>`
- Read by most screens via `ref.watch(authStateProvider).valueOrNull`
