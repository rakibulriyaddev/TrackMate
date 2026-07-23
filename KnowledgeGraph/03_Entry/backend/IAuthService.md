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
| `AuthenticateAsync(string? accessToken, string? refreshToken)` | `Task<AuthenticateResult>` | Validates the access token; falls back to refreshing via `refreshToken` if it's missing/expired. Used by [[../../_Shared/backend/AppController\|AppController]]'s `POST /api/app/authenticate` — the app's cold-start auth decision. |

Throws `UnauthorizedAccessException` for invalid OAuth tokens or expired/revoked refresh tokens (`AuthenticateAsync` catches this internally and returns `IsAuthenticated = false` instead of propagating).
Throws `NotSupportedException` for an unrecognised OAuth provider name.

## Implementation

[[AuthService]]
