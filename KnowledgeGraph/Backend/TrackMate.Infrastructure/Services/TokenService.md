---
title: TokenService.cs
type: file
cs_path: TrackMate.Infrastructure/Services/TokenService.cs
---

# TokenService.cs

## Purpose

Implements `ITokenService`. Generates JWT access tokens and opaque refresh tokens. Registered as a Singleton.

## `GenerateAccessToken(AuthModel authModel)`

Reads from `IConfiguration`:
- `Jwt:Secret` — HMAC-SHA256 signing key
- `Jwt:Issuer`
- `Jwt:Audience`
- `Jwt:ExpirationMinutes` — defaults to 60

**JWT Claims:**

| Claim | Value |
|-------|-------|
| `"UserId"` | `authModel.UserId` |
| `"Username"` | `authModel.Identifier` (the username) |

Note: No `"Email"` or `"Role"` claims are currently set, so `TellMe.Email` and `TellMe.Role` will always be null.

Signing: `HmacSha256` with `ClockSkew = TimeSpan.Zero` enforced at validation.

## `GenerateRefreshToken()`

```csharp
var randomBytes = RandomNumberGenerator.GetBytes(64);
return Convert.ToBase64String(randomBytes);
```

Returns a 64-byte cryptographically random string in Base64. This becomes the `RefreshTokenModel.Id` for O(1) lookup.

## Dependencies

- [[../../TrackMate.Application/Interfaces/ITokenService]]
- [[../../TrackMate.Domain/Models/AccountModel]] — `AuthModel`
