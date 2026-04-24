---
title: AuthService.cs
type: file
cs_path: TrackMate.Infrastructure/Services/AuthService.cs
---

# AuthService.cs

## Purpose

Implements `IAuthService`. Handles user registration, login, token refresh, and password hashing/verification. Registered as a Singleton.

## Password Hashing

| Setting | Value |
|---------|-------|
| Algorithm | PBKDF2-SHA256 (`Rfc2898DeriveBytes.Pbkdf2`) |
| Iterations | 100,000 |
| Salt size | 32 bytes (`RandomNumberGenerator.GetBytes`) |
| Hash size | 32 bytes |
| Storage | `[salt (32)][hash (32)]` = 64 bytes total in `AuthModel.Secret` |

`VerifyPassword` uses `CryptographicOperations.FixedTimeEquals` — constant-time comparison to prevent timing attacks.

## Methods

### `IsUsernameExistsAsync(string username)`
Computes `authId = AuthHelper.GetAuthId(UsernamePassword, username)` and does a direct `GetItemByIdAsync<AuthModel>` — O(1) lookup.

### `RegisterWithUsernamePasswordAsync(RegisterModel)`
1. Creates `AccountModel` with a new `Guid` ID.
2. Creates `AuthModel` — `UserId = account.GetItemId()`, hashed password.
3. Generates access token and refresh token.
4. Saves both models.
5. Returns `AuthResponse`.

### `LoginWithUsernamePasswordAsync(LoginModel)`
1. Looks up `AuthModel` by `authId`.
2. Verifies password with `VerifyPassword`.
3. Generates new token pair (issues a new refresh token each login).
4. Updates `LastUsedAt` and saves.
5. Returns `AuthResponse`.

### `RefreshTokenAsync(string refreshToken)`
1. Loads `RefreshTokenModel` by token (O(1) — token is the ID).
2. Rejects if revoked or expired.
3. Sets `IsRevoked = true`, saves old token.
4. Loads `AuthModel` via `storedToken.AuthId`.
5. Generates new token pair.
6. Returns `AuthResponse`.

### `CreateAndSaveRefreshTokenAsync(AuthModel)` — private
Creates a `RefreshTokenModel` with `Id = rawToken`, saves it, and returns the raw token. Expiry from `Jwt:RefreshExpirationDays` (default 30).

## Dependencies

- [[../../TrackMate.Application/Interfaces/ITokenService]] — `TokenService`
- [[../../TrackMate.Application/Interfaces/IDatabaseContext]] — `MongoDbContext`
- [[../../TrackMate.Domain/Helpers/AuthHelper]]
- [[../../TrackMate.Domain/Models/AccountModel]] — `AuthModel`, `AccountModel`, `AuthType`
- [[../../TrackMate.Domain/Models/RefreshTokenModel]]
