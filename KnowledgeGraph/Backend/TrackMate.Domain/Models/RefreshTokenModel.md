---
title: RefreshTokenModel.cs
type: file
cs_path: TrackMate.Domain/Models/RefreshTokenModel.cs
---

# RefreshTokenModel.cs

## Purpose

MongoDB document representing a single-use JWT refresh token.

## `RefreshTokenModel` — MongoDB collection: `refreshtokenmodel`

| Field | Type | Description |
|-------|------|-------------|
| `UserId` | `string` | The user this token was issued for |
| `AuthId` | `string` | The `AuthModel.Id` — used to reload the auth record on refresh |
| `IsRevoked` | `bool` | Set to `true` after the token is used (rotation) |
| `ExpiresAt` | `DateTime` | Expiry timestamp (configured via `Jwt:RefreshExpirationDays`, default 30 days) |
| `CreatedAt` | `DateTime` | UTC issuance time |

**ID**: The raw token string (64 random bytes → Base64). Storing the token as the ID enables O(1) lookup by value — no index needed.

## Rotation Pattern

Each `POST /auth/refresh` call:
1. Looks up the token by ID.
2. Verifies not revoked and not expired.
3. Sets `IsRevoked = true` and saves.
4. Issues a new token and a new access token.

Old revoked tokens are not deleted — they remain as an audit trail.
