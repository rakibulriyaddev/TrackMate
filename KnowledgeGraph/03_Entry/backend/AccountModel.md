---
title: AccountModel.cs
type: file
cs_path: TrackMate.Domain/Models/AccountModel.cs
---

# AccountModel.cs

## Purpose

Defines user account and authentication models. One file contains two related entities plus the `AuthType` enum.

## `AuthType` Enum

```csharp
enum AuthType { UsernamePassword, EmailOtp, PhoneOtp, OAuthGoogle, OAuthFacebook, Passkey }
```

Currently only `UsernamePassword` is used. The enum is stored as its integer index in the DB.

## `AuthModel` — MongoDB collection: `authmodel`

| Field | Type | Description |
|-------|------|-------------|
| `UserId` | `string` | References the `AccountModel.Id` |
| `Type` | `AuthType` | Which auth method this record covers |
| `Identifier` | `string` | Username, email, phone, or OAuth subject |
| `Secret` | `byte[]?` | PBKDF2 hash for passwords; null for OAuth/Passkey |
| `IsVerified` | `bool` | Email/phone verification state |
| `LastUsedAt` | `DateTime` | Last successful auth timestamp |

**ID**: `AuthHelper.GetAuthId(Type, Identifier)` → MD5 of `"{type}/{identifier}"`. This makes username lookup O(1).

## `AccountModel` — MongoDB collection: `accountmodel`

| Field | Type | Description |
|-------|------|-------------|
| `FullName` | `string` | Set during registration |
| `Nickname` | `string` | Currently unused |
| `PhotoUrl` | `string` | Profile photo URL (currently empty) |
| `CreatedAt` | `DateTime` | UTC creation time |

**ID**: Pre-assigned `Guid.NewGuid().ToString()` during `AuthService.RegisterWithUsernamePasswordAsync`.

## Notes

One user has one `AccountModel` and can have multiple `AuthModel` records (one per auth type). Currently only UsernamePassword is implemented.

## Dependencies

- [[../Helpers/AuthHelper]] — `GetAuthId()`
- [[../Extensions/ChecksumExtension]] — used by `AuthHelper`
