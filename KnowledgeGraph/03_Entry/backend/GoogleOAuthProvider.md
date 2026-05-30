---
title: GoogleOAuthProvider.cs
type: file
cs_path: TrackMate.Infrastructure/OAuth/GoogleOAuthProvider.cs
---

# GoogleOAuthProvider.cs

## Purpose

Implements `IOAuthProvider` for Google Sign-In. Verifies a Google id_token by calling the Google `tokeninfo` endpoint, validates the token audience, and maps the response into an `OAuthProfile`.

## Key Class

**`GoogleOAuthProvider : IOAuthProvider`**

| Member | Description |
|--------|-------------|
| `ProviderName` | `"google"` |
| `VerifyTokenAsync(idToken)` | GETs `https://oauth2.googleapis.com/tokeninfo?id_token={token}`, validates audience, returns `OAuthProfile` |

## Verification Flow

```
GET https://oauth2.googleapis.com/tokeninfo?id_token={idToken}
  ├─ non-2xx response  → throw UnauthorizedAccessException
  ├─ empty body        → throw UnauthorizedAccessException
  ├─ aud not in _allowedClientIds (if any configured) → throw UnauthorizedAccessException
  ├─ sub missing       → throw UnauthorizedAccessException
  └─ success           → return OAuthProfile { Sub, DisplayName, Email, PhotoUrl }
```

## Configuration

Read from `IConfiguration` in the constructor:

| Key | Purpose |
|-----|---------|
| `Google:AndroidClientId` | Android OAuth 2.0 Client ID |
| `Google:WebClientId` | Web OAuth 2.0 Client ID |

Both are optional — if neither is configured, audience validation is skipped. At least one should be set in production.

## Notes

Uses a typed `HttpClient` injected by `AddHttpClient<GoogleOAuthProvider>()` in [[ServiceExtensions]], which ensures proper `HttpClientFactory` lifecycle management (connection pooling, DNS refresh).

## Dependencies

- [[IOAuthProvider]] — interface
- [[OAuthProfile]] — returned DTO
- Registered and resolved via [[IOAuthProviderFactory]] / [[OAuthProviderFactory]]
