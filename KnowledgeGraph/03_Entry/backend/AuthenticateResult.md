---
title: AuthenticateResult.cs
type: file
cs_path: TrackMate.Domain/DTOs/AuthenticateResult.cs
---

# AuthenticateResult.cs

## `AuthenticateResult`

Internal result of [[AuthService|AuthService]]'s `AuthenticateAsync` — [[../../_Shared/backend/AppController|AppController]] flattens this together with the assembly version into the actual `POST /api/app/authenticate` JSON response.

| Property | Type | Description |
|----------|------|-------------|
| `IsAuthenticated` | `bool` (required) | `true` if the access token was already valid, or the refresh-token fallback succeeded |
| `AccessToken` | `string?` | Only set when token rotation happened (access token was expired and got refreshed) |
| `RefreshToken` | `string?` | Only set alongside `AccessToken` — same rotation |
