---
title: OAuthProfile.cs
type: file
cs_path: TrackMate.Domain/DTOs/OAuthProfile.cs
---

# OAuthProfile.cs

## Purpose

Normalised user profile returned by any `IOAuthProvider` after successful token verification. Provides a provider-agnostic shape so `AuthService` does not need to know whether the token came from Google, Facebook, or any other provider.

## Properties

| Property | Type | Description |
|----------|------|-------------|
| `Sub` | `string` (required) | Provider's unique subject identifier — used as the `AuthModel.Identifier` |
| `DisplayName` | `string` (required) | Full name from the provider profile |
| `Email` | `string?` | Email address (may be absent for some providers) |
| `PhotoUrl` | `string?` | Profile picture URL |

## Dependencies

- Produced by [[IOAuthProvider]] implementations
- Consumed by [[AuthService]] to upsert [[AccountModel]] and [[AuthModel]]
