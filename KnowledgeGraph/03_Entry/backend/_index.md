---
title: 03_Entry/backend/
type: index
---

# 03_Entry / backend

Authentication surface: register, login, and token refresh. All endpoints are under `/api/auth`.

## Files

| Name | Purpose |
|------|---------|
| [[AuthController]] | `POST /register`, `POST /login`, `POST /refresh` endpoints |
| [[IAuthService]] | Interface contract for registration, login, and refresh |
| [[AuthService]] | Implementation — PBKDF2-SHA256 hashing, upsert-first persistence |
| [[ITokenService]] | Interface contract for JWT + refresh token generation |
| [[TokenService]] | JWT signing (HS256, 1 h expiry) and cryptographically random refresh tokens |
| [[AuthHelper]] | Static helpers: extract `userId` claim from `HttpContext.User` |
| [[AccountModel]] | MongoDB document: `userId`, `fullName`, `photoUrl` |
| [[AuthModel]] | MongoDB document: per-method credential (PBKDF2 hash, OAuth subject, etc.) |
| [[AuthType]] | Enum: `UsernamePassword`, `EmailOtp`, `OAuthGoogle`, … |
| [[RefreshTokenModel]] | MongoDB document: single-use token with `IsRevoked` + `ExpiresAt` |
| [[LoginModel]] | Request DTO: `username`, `password` |
| [[RegisterModel]] | Request DTO: `fullName`, `username`, `password` |
| [[RefreshRequest]] | Request DTO: `refreshToken` string |
| [[AuthResponse]] | Response DTO: `token`, `refreshToken`, `userId`, `username` |

## Auth Flow
```
POST /register
  → AuthService.RegisterAsync
      → PBKDF2 hash password
      → upsert AccountModel (fullName, photoUrl)
      → upsert AuthModel (UsernamePassword method)
      → TokenService.GenerateJwt + GenerateRefreshToken
      → return AuthResponse

POST /login
  → AuthService.LoginAsync
      → lookup AuthModel by username
      → verify PBKDF2 hash
      → TokenService.GenerateJwt + GenerateRefreshToken
      → return AuthResponse

POST /refresh
  → AuthService.RefreshAsync
      → validate refreshToken (not revoked, not expired)
      → revoke old token (IsRevoked = true)
      → issue new JWT + new refreshToken
      → return AuthResponse
```

## Key Design Decisions
- Deterministic `userId` = MD5 of `"UsernamePassword:{username}"` — enables O(1) lookups without a username index (see [[_Shared/backend/ChecksumExtension|ChecksumExtension]])
- Refresh tokens are one-time use; each refresh rotates the token
- PBKDF2 with SHA-256, 100 000 iterations, 32-byte output
