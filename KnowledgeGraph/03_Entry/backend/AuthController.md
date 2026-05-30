---
title: AuthController.cs
type: file
cs_path: TrackMate.Api/Controllers/AuthController.cs
---

# AuthController.cs

## Purpose

Handles OAuth sign-in and refresh-token rotation. All endpoints are public (no `[Authorize]`). Email/password login and registration were removed when the app migrated to OAuth-only authentication.

## Route

`api/auth` (`[Route("api/[controller]")]`)

## Endpoints

| Method | Route | Auth | Rate Limit | Description |
|--------|-------|------|-----------|-------------|
| `POST` | `signin/oauth` | None | `"login"` | Exchange an OAuth id_token for a TrackMate token pair |
| `POST` | `refresh` | None | `"login"` | Rotates the refresh token |

### `POST signin/oauth`
Body: `OAuthSignInRequest` (`Provider`, `IdToken`)
1. Delegates to `IAuthService.SignInWithOAuthAsync(provider, idToken)`.
2. On success: `200 AuthResponse`.
3. `NotSupportedException` → `400` (unknown OAuth provider).
4. `UnauthorizedAccessException` → `401 "OAuth token verification failed."`.

### `POST refresh`
Body: `RefreshRequest` (`RefreshToken`)
- On success: `200 AuthResponse` with new access + new refresh token
- `UnauthorizedAccessException` → `401 "Invalid or expired refresh token"`

## Dependencies

- [[IAuthService]] — injected via constructor
- [[OAuthSignInRequest]], [[RefreshRequest]], [[AuthResponse]]
