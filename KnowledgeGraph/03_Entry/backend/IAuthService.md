---
title: IAuthService.cs
type: file
cs_path: TrackMate.Application/Interfaces/IAuthService.cs
---

# IAuthService.cs

## `IAuthService`

Contract for user authentication operations.

| Method | Returns | Description |
|--------|---------|-------------|
| `IsUsernameExistsAsync(string username)` | `Task<bool>` | Checks if an `AuthModel` record exists for the username |
| `RegisterWithUsernamePasswordAsync(RegisterModel)` | `Task<AuthResponse>` | Creates account + auth record, returns token pair |
| `LoginWithUsernamePasswordAsync(LoginModel)` | `Task<AuthResponse>` | Verifies password, returns token pair |
| `RefreshTokenAsync(string refreshToken)` | `Task<AuthResponse>` | Rotates refresh token, returns new token pair |

Throws `UnauthorizedAccessException` for invalid credentials or expired/revoked tokens.

## Implementation

[[../../TrackMate.Infrastructure/Services/AuthService]]
