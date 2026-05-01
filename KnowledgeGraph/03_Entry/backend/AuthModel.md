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
| `Identifier` | `string` | Username, email, phone, or OAuth subject |
| `Secret` | `byte[]?` | PBKDF2-SHA256 hash for passwords; null for OAuth/Passkey |
| `IsVerified` | `bool` | Email/phone verification state |
| `LastUsedAt` | `DateTime` | Timestamp of the last successful auth |

**ID**: `AuthHelper.GetAuthId(Type, Identifier)` → MD5 of `"{type}/{identifier}"`. Makes username lookup O(1) with no secondary index.

## Dependencies

- [[RepositoryItem]] — base class
- [[AuthType]] — discriminates the auth method
- [[AuthHelper]] — computes the deterministic document ID
- [[AccountModel]] — the profile document this credential belongs to

## Notes

PBKDF2 with SHA-256, 100 000 iterations, 32-byte output. The `Secret` field is null for non-password methods (OAuth, Passkey) — verification for those paths is not yet implemented.
