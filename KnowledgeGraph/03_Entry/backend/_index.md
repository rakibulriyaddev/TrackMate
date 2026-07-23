---
title: 03_Entry/backend/
type: index
---

# 03_Entry / backend

Authentication surface: OAuth sign-in and token refresh. All endpoints are under `/api/auth`. Email/password registration and login were removed — account creation now happens automatically on first OAuth sign-in.

## Files

| Name | Purpose |
|------|---------|
| [[AuthController]] | `POST /signin/oauth`, `POST /refresh` endpoints |
| [[IAuthService]] | Interface contract for OAuth sign-in and refresh |
| [[AuthService]] | Implementation — verifies OAuth token, upserts account, issues token pair |
| [[ITokenService]] | Interface contract for JWT + refresh token generation and validation |
| [[TokenService]] | JWT signing (HS256, 1 h expiry), validation, and cryptographically random refresh tokens |
| [[IOAuthProvider]] | Interface: `ProviderName` + `VerifyTokenAsync` |
| [[IOAuthProviderFactory]] | Factory interface: resolves `IOAuthProvider` by provider name |
| [[GoogleOAuthProvider]] | Verifies Google id_token via `tokeninfo` endpoint; validates audience |
| [[OAuthProviderFactory]] | Resolves provider from DI-injected `IEnumerable<IOAuthProvider>` |
| [[OAuthProfile]] | Normalised OAuth profile DTO (Sub, DisplayName, Email, PhotoUrl) |
| [[OAuthSignInRequest]] | Request DTO: `{ Provider, IdToken }` |
| [[AuthHelper]] | Static helpers: compute deterministic `authId` from type + identifier |
| [[AccountModel]] | MongoDB document: `userId`, `fullName`, `photoUrl` |
| [[AuthModel]] | MongoDB document: per-method credential (OAuth subject, DisplayName, IsVerified) |
| [[AuthType]] | Enum: `UsernamePassword`, `EmailOtp`, `OAuthGoogle`, `OAuthFacebook`, … |
| [[RefreshTokenModel]] | MongoDB document: single-use token with `IsRevoked` + `ExpiresAt` |
| [[RefreshRequest]] | Request DTO: `refreshToken` string |
| [[AuthResponse]] | Response DTO: `accessToken`, `refreshToken` |
| [[AuthenticateRequest]] | Request DTO for `POST /api/app/authenticate`: nullable `refreshToken` string |
| [[AuthenticateResult]] | Internal result DTO for `AuthService.AuthenticateAsync`: `isAuthenticated` + optional rotated tokens |
| [[LoginModel]] | **Removed** — email/password login replaced by OAuth |
| [[RegisterModel]] | **Removed** — registration is automatic on first OAuth sign-in |

## Auth Flow

```
POST /api/auth/signin/oauth  { provider, idToken }
  → AuthService.SignInWithOAuthAsync
      → OAuthProviderFactory.GetProvider(provider)
      → IOAuthProvider.VerifyTokenAsync(idToken) → OAuthProfile
      → lookup AuthModel by deterministic authId
          ├─ not found → create AccountModel + AuthModel
          └─ found     → update DisplayName + LastUsedAt
      → TokenService.GenerateAccessToken + GenerateRefreshToken
      → return AuthResponse

POST /api/auth/refresh  { refreshToken }
  → AuthService.RefreshTokenAsync
      → validate + revoke old RefreshTokenModel
      → issue new access token + new refresh token
      → return AuthResponse
```

## Key Design Decisions

- Deterministic `authId` = MD5 of `"{authType}/{sub}"` — enables O(1) lookups without a secondary index (see [[ChecksumExtension]])
- Refresh tokens are one-time use; each refresh rotates the token
- Adding a new OAuth provider requires only: implement `IOAuthProvider`, register it in [[ServiceExtensions]] — `OAuthProviderFactory` picks it up automatically
