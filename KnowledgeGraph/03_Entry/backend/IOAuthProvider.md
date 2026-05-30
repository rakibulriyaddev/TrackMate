---
title: IOAuthProvider.cs
type: file
cs_path: TrackMate.Application/Interfaces/IOAuthProvider.cs
---

# IOAuthProvider.cs

## Purpose

Abstraction for a third-party OAuth provider. Each concrete implementation (e.g. `GoogleOAuthProvider`) handles the provider-specific token verification and normalises the result into an `OAuthProfile`.

## Key Interface

**`IOAuthProvider`**

| Member | Type | Description |
|--------|------|-------------|
| `ProviderName` | `string` (get) | Lowercase provider key used for routing, e.g. `"google"` |
| `VerifyTokenAsync(string idToken)` | `Task<OAuthProfile>` | Verifies the id_token with the provider and returns a normalised profile |

Throws `UnauthorizedAccessException` if the token is invalid or fails audience validation.

## Dependencies

- [[OAuthProfile]] — returned by `VerifyTokenAsync`
- Resolved by [[IOAuthProviderFactory]]
- Implemented by [[GoogleOAuthProvider]]
