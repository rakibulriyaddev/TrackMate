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
| `isValidPassword(value)` | Required + min 8 chars + ≥1 uppercase + ≥1 lowercase + ≥1 digit + ≥1 special character |
| `isValidUsername(value)` | Required + min 3 chars + only `[a-zA-Z0-9_]` |
| `isValidName(value)` | Required + min 2 characters |

## Dependencies

- Used by [[login_screen]] (`isValidUsername`, `isValidPassword`)
- Used by [[register_screen]] (`isValidName`, `isValidUsername`, `isValidPassword`)
- Used by [[auth_text_field]] (passed as `validator` prop)

## Notes

- Password rules mirror the backend `RegisterModel` regex — both must stay in sync if the policy changes.
