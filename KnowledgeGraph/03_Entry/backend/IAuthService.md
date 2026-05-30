---
title: IAuthService.cs
type: file
cs_path: TrackMate.Application/Interfaces/IAuthService.cs
---

# IAuthService.cs

## `IAuthService`

Contract for user authentication operations. The app is OAuth-only — email/password methods (`RegisterWithUsernamePasswordAsync`, `LoginWithUsernamePasswordAsync`, `IsUsernameExistsAsync`) have been removed.

| Method | Returns | Description |
|--------|---------|-------------|
| `SignInWithOAuthAsync(string provider, string idToken)` | `Task<AuthResponse>` | Verifies the OAuth id_token, upserts account + auth record, returns token pair |
| `RefreshTokenAsync(string refreshToken)` | `Task<AuthResponse>` | Rotates refresh token, returns new token pair |

Throws `UnauthorizedAccessException` for invalid OAuth tokens or expired/revoked refresh tokens.
Throws `NotSupportedException` for an unrecognised OAuth provider name.

## Implementation

[[AuthService]]
