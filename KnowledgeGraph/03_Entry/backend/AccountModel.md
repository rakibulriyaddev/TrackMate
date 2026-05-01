---
title: AccountModel.cs
type: file
cs_path: TrackMate.Domain/Models/AccountModel.cs
---

# AccountModel.cs

## Purpose

Defines the user profile document stored in the `accountmodel` MongoDB collection. Each registered user has exactly one `AccountModel`.

## Key Classes / Functions

- **`AccountModel : RepositoryItem`** — user profile (display name, photo, creation time)

## `AccountModel` — MongoDB collection: `accountmodel`

| Field | Type | Description |
|-------|------|-------------|
| `FullName` | `string` | Set during registration |
| `Nickname` | `string` | Currently unused |
| `PhotoUrl` | `string` | Profile photo URL (currently empty) |
| `CreatedAt` | `DateTime` | UTC creation time |

**ID**: Pre-assigned `Guid.NewGuid().ToString()` during `AuthService.RegisterWithUsernamePasswordAsync`.

## Dependencies

- [[RepositoryItem]] — base class providing `Id` and MongoDB mapping
- [[AuthModel]] — companion document storing auth credentials (split into its own file)
- [[AuthType]] — enum used by `AuthModel` (split into its own file)

## Notes

One user has one `AccountModel` and can have multiple `AuthModel` records (one per auth type). Currently only `UsernamePassword` is implemented.
