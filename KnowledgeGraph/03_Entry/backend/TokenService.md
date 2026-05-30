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
| `"Username"` | `authModel.DisplayName ?? authModel.Identifier` |

`DisplayName` is preferred so the client shows the user's OAuth display name. Falls back to `Identifier` (the OAuth `sub`) if `DisplayName` is not set.

Signing: `HmacSha256` with `ClockSkew = TimeSpan.Zero` enforced at validation.

## `GenerateRefreshToken()`

```csharp
var randomBytes = RandomNumberGenerator.GetBytes(64);
return Convert.ToBase64String(randomBytes);
```

Returns a 64-byte cryptographically random string in Base64. This becomes the `RefreshTokenModel.Id` for O(1) lookup.

## Dependencies

- [[ITokenService]]
- [[AuthModel]]
