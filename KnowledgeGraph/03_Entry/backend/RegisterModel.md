---
title: RegisterModel.cs
type: file
cs_path: TrackMate.Domain/DTOs/RegisterModel.cs
---

# RegisterModel.cs

## Purpose

Request body DTO for `POST /api/auth/register/username-password`. Carries the three fields required to create a new account and declares their validation constraints via Data Annotations.

## Key Classes / Functions

- **`RegisterModel`** — plain DTO with three required string properties; validated by ASP.NET model binding before the controller body runs.

## Properties

| Property | Type | Validation |
|----------|------|------------|
| `FullName` | `string` (required) | `[MinLength(2)]` — at least 2 characters |
| `Username` | `string` (required) | `[MinLength(3)]` + regex `^[a-zA-Z0-9_]+$` (letters, digits, underscores only) |
| `Password` | `string` (required) | Regex enforcing min 8 chars, ≥1 uppercase, ≥1 lowercase, ≥1 digit, ≥1 special character |

## Data Flow / Sequence

```
POST /api/auth/register/username-password
  → ASP.NET model binding validates RegisterModel
  → AuthController.Register(RegisterModel)
  → AuthService.RegisterAsync(model)
  → AccountModel created, AuthModel (identifier = Username) stored
```

## Dependencies

- [[AuthController]] — receives this DTO in the register endpoint
- [[AuthService]] — consumes `FullName`, `Username`, `Password`
- [[AccountModel]] — `FullName` is stored here
- [[AuthModel]] — `Username` becomes `Identifier`

## Notes

- Password validation is intentionally duplicated on the Flutter side (`isValidPassword` in [[validators]]) so the user gets instant feedback before a network round-trip.
