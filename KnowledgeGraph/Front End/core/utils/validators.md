---
title: validators.dart
type: file
dart_path: lib/core/utils/validators.dart
---

# validators.dart

## Purpose

Static form-field validators. Each returns `null` on success or an error message string on failure — matching Flutter's `FormField.validator` signature.

## Key Class

**`Validators`** — all static, private constructor.

## Validators

| Method | Rules |
|--------|-------|
| `isValidEmail(value)` | Required + regex `^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}$` |
| `isValidPassword(value)` | Required + min 6 characters |
| `isValidUsername(value)` | Required + min 3 chars + only `[a-zA-Z0-9_]` |
| `isValidName(value)` | Required + min 2 characters |

## Dependencies

- Used by [[../../features/auth/presentation/screens/login_screen]] (`isValidUsername`, `isValidPassword`)
- Used by [[../../features/auth/presentation/screens/register_screen]] (`isValidName`, `isValidUsername`, `isValidPassword`)
- Used by [[../../features/auth/presentation/widgets/auth_text_field]] (passed as `validator` prop)
