---
title: AuthController.cs
type: file
cs_path: TrackMate.Api/Controllers/AuthController.cs
---

# AuthController.cs

## Purpose

Handles user registration, login, and refresh-token rotation. No `[Authorize]` attribute — all endpoints are public. The `"login"` rate-limit policy is applied to login and refresh.

## Route

`api/auth` (`[Route("api/[controller]")]`)

## Endpoints

| Method | Route | Auth | Rate Limit | Description |
|--------|-------|------|-----------|-------------|
| `POST` | `register/username-password` | None | None | Registers a new account |
| `POST` | `login/username-password` | None | `"login"` | Authenticates and returns tokens |
| `POST` | `refresh` | None | `"login"` | Rotates the refresh token |

### `POST register/username-password`
Body: `RegisterModel` (`FullName`, `Username`, `Password`)
1. Checks `IsUsernameExistsAsync` — returns `400 "Username is taken"` if duplicate.
2. Calls `RegisterWithUsernamePasswordAsync` → returns `AuthResponse`.

### `POST login/username-password`
Body: `LoginModel` (`Username`, `Password`)
- On success: `200 AuthResponse`
- `UnauthorizedAccessException` → `401 "Invalid username or password"`
- Other exception → `400`

### `POST refresh`
Body: `RefreshRequest` (`RefreshToken`)
- On success: `200 AuthResponse` with new access + new refresh token
- `UnauthorizedAccessException` → `401 "Invalid or expired refresh token"`

## Dependencies

- [[../../TrackMate.Application/Interfaces/IAuthService]] — injected via constructor
- [[../../TrackMate.Domain/DTOs/LoginModel]], [[../../TrackMate.Domain/DTOs/RegisterModel]], [[../../TrackMate.Domain/DTOs/RefreshRequest]], [[../../TrackMate.Domain/DTOs/AuthResponse]]
