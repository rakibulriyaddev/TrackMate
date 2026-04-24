---
title: RegisterModel.cs
type: file
cs_path: TrackMate.Domain/DTOs/RegisterModel.cs
---

# RegisterModel.cs

## `RegisterModel`

Request body for `POST /api/auth/register/username-password`.

| Property | Type | Notes |
|----------|------|-------|
| `FullName` | `string` (required) | Stored in `AccountModel.FullName` |
| `Username` | `string` (required) | Becomes the `AuthModel.Identifier` |
| `Password` | `string` (required) | Hashed via PBKDF2-SHA256 before storage |
