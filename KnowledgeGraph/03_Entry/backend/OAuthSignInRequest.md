---
title: OAuthSignInRequest.cs
type: file
cs_path: TrackMate.Domain/DTOs/OAuthSignInRequest.cs
---

# OAuthSignInRequest.cs

## Purpose

Request body DTO for `POST /api/auth/signin/oauth`. The Flutter client performs the native OAuth sign-in flow, obtains an id_token from the provider SDK, and sends it here for server-side verification.

## Properties

| Property | Type | Description |
|----------|------|-------------|
| `Provider` | `string` (required) | Provider name, e.g. `"google"` |
| `IdToken` | `string` (required) | Raw id_token from the native OAuth SDK |

## Dependencies

- Received by [[AuthController]]
- Values forwarded to [[IAuthService.SignInWithOAuthAsync]]
