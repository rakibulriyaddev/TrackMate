---
title: AuthModel.cs
type: file
cs_path: TrackMate.Domain/Models/AuthModel.cs
---

# AuthModel.cs

## Purpose

Stores one authentication credential per auth method per user in the `authmodel` MongoDB collection. A user may accumulate multiple `AuthModel` records (one per `AuthType`) as they link additional login methods.

## Key Classes / Functions

- **`AuthModel : RepositoryItem`** — credential document for a single auth method

## `AuthModel` — MongoDB collection: `authmodel`

| Field | Type | Description |
|-------|------|-------------|
| `UserId` | `string` | References the owning `AccountModel.Id` |
| `Type` | `AuthType` | Which auth method this record covers |
| `Identifier` | `string` | OAuth subject (`sub` claim) or username for password-based methods |
| `Secret` | `byte[]?` | PBKDF2-SHA256 hash for passwords; `null` for OAuth |
| `DisplayName` | `string?` | Human-readable name from the OAuth profile; updated on every sign-in |
| `IsVerified` | `bool` | Always `true` for OAuth (the provider has already verified the identity) |
| `LastUsedAt` | `DateTime` | Timestamp of the last successful auth |

**ID**: `AuthHelper.GetAuthId(Type, Identifier)` → MD5 of `"{type}/{identifier}"`. Makes subject lookup O(1) with no secondary index.

## Dependencies

- [[RepositoryItem]] — base class
- [[AuthType]] — discriminates the auth method
- [[AuthHelper]] — computes the deterministic document ID
- [[AccountModel]] — the profile document this credential belongs to

## Notes

`Secret` is `null` for all OAuth records — token verification is handled by `GoogleOAuthProvider` before `AuthService` ever writes the `AuthModel`. `DisplayName` is refreshed from the OAuth profile on every sign-in so it stays in sync with the user's provider profile.
