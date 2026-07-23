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

## `ValidateAccessToken(string token)`

Builds the same `TokenValidationParameters` used by the JWT bearer middleware in [[ServiceExtensions]] (issuer, audience, HMAC-SHA256 key from `Jwt:Secret`, `ClockSkew = TimeSpan.Zero`) and calls `JwtSecurityTokenHandler().ValidateToken(token, parameters, out _)`. Returns `true` on success, `false` on any exception (expired, malformed, wrong signature, wrong issuer/audience). Deliberately duplicates the validation parameters rather than sharing them with `ServiceExtensions` — this runs outside the authentication pipeline, on an endpoint (`POST /api/app/authenticate`) that has no `[Authorize]` attribute and must accept an already-expired token as input rather than rejecting it upstream.

## Dependencies

- [[ITokenService]]
- [[AuthModel]]
