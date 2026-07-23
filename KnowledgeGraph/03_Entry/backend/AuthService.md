---
title: AuthService.cs
type: file
cs_path: TrackMate.Infrastructure/Services/AuthService.cs
---

# AuthService.cs

## Purpose

Implements `IAuthService`. Handles OAuth sign-in (upsert-first account creation), token refresh, and refresh-token rotation. Registered as a Singleton. The previous email/password implementation (PBKDF2 hashing, `Register`, `Login`) has been removed.

## Methods

### `SignInWithOAuthAsync(string provider, string idToken)`
1. Resolves the correct `IOAuthProvider` via `_providerFactory.GetProvider(provider)`.
2. Calls `oauthProvider.VerifyTokenAsync(idToken)` → `OAuthProfile`.
3. Maps `provider` string → `AuthType` enum (`google` → `OAuthGoogle`, etc.).
4. Computes `authId = AuthHelper.GetAuthId(authType, profile.Sub)` — deterministic ID.
5. **Upsert logic**:
   - **First sign-in**: creates a new `AccountModel` (new `Guid` ID, `FullName`, `PhotoUrl`) and a new `AuthModel` (`IsVerified = true`). Saves both.
   - **Returning user**: updates `DisplayName` and `LastUsedAt` on the existing `AuthModel`. Saves.
6. Issues a new access token + refresh token pair via `_tokenService` and returns `AuthResponse`.

### `RefreshTokenAsync(string refreshToken)`
1. Loads `RefreshTokenModel` by token (O(1) — token is the ID).
2. Rejects if revoked or expired.
3. Sets `IsRevoked = true`, saves old token.
4. Loads `AuthModel` via `storedToken.AuthId`.
5. Issues new token pair and returns `AuthResponse`.

### `CreateAndSaveRefreshTokenAsync(AuthModel)` — private
Creates a `RefreshTokenModel` with `Id = rawToken`, saves it, and returns the raw token. Expiry from `Jwt:RefreshExpirationDays` (default 30).

### `AuthenticateAsync(string? accessToken, string? refreshToken)`
Backs `POST /api/app/authenticate` — the app's cold-start auth decision, called once from [[../../_Shared/frontend/app_version_service|app_version_service]] before the router mounts.
1. If `accessToken` is non-empty and `_tokenService.ValidateAccessToken(accessToken)` passes → `AuthenticateResult { IsAuthenticated = true }` (no rotation — the existing tokens are still good).
2. Else, if `refreshToken` is empty → `AuthenticateResult { IsAuthenticated = false }`.
3. Else, calls `RefreshTokenAsync(refreshToken)`. Success → `IsAuthenticated = true` plus the rotated `AccessToken`/`RefreshToken`. `UnauthorizedAccessException` (revoked/expired/unknown refresh token) is caught here and turned into `IsAuthenticated = false` rather than bubbling up as a 401 — the endpoint always returns `200 OK` with the auth verdict in the body.

## Data Flow

```
POST /api/auth/signin/oauth  { provider, idToken }
  → AuthController.SignInWithOAuth
  → AuthService.SignInWithOAuthAsync
      → OAuthProviderFactory.GetProvider(provider)
      → IOAuthProvider.VerifyTokenAsync(idToken) → OAuthProfile
      → GetItemByIdAsync<AuthModel>(authId)
          ├─ null  → create AccountModel + AuthModel, save both
          └─ found → update DisplayName + LastUsedAt, save
      → TokenService.GenerateAccessToken + GenerateRefreshToken
      → return AuthResponse
```

## Dependencies

- [[ITokenService]] — `TokenService`
- [[IDatabaseContext]] — `MongoDbContext`
- [[IOAuthProviderFactory]] — resolves the concrete OAuth provider
- [[AuthHelper]]
- [[AccountModel]], [[AuthModel]], [[AuthType]], [[RefreshTokenModel]]
- [[AuthenticateRequest]], [[AuthenticateResult]] — DTOs for `AuthenticateAsync`
