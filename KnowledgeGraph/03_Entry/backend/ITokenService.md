---
title: ITokenService.cs
type: file
cs_path: TrackMate.Application/Interfaces/ITokenService.cs
---

# ITokenService.cs

## `ITokenService`

Contract for token generation.

| Method | Returns | Description |
|--------|---------|-------------|
| `GenerateAccessToken(AuthModel authModel)` | `string` | Signed JWT with `UserId` and `Username` claims |
| `GenerateRefreshToken()` | `string` | 64 cryptographically random bytes, Base64 encoded |
| `ValidateAccessToken(string token)` | `bool` | Full JWT validation (signature, issuer, audience, expiry) — `true` if the token is still good, `false` on any failure. Backs `AuthService.AuthenticateAsync`'s "is the current access token still usable" check. |

## Implementation

[[../../TrackMate.Infrastructure/Services/TokenService]]
