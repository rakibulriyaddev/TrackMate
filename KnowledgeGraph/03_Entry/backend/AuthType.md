---
title: AuthType.cs
type: file
cs_path: TrackMate.Domain/Models/Enums/AuthType.cs
---

# AuthType.cs

## Purpose

Enum that discriminates which authentication method an `AuthModel` record represents. Stored as its integer index in MongoDB.

## Key Classes / Functions

- **`AuthType`** — `UsernamePassword`, `EmailOtp`, `PhoneOtp`, `OAuthGoogle`, `OAuthFacebook`, `Passkey`

## Notes

Only `UsernamePassword` is currently implemented. The other values are placeholders for future auth methods. The integer value is baked into the deterministic `AuthModel` ID via `AuthHelper.GetAuthId(type, identifier)`, so changing enum ordering would break existing records.

## Dependencies

- [[AuthModel]] — uses `AuthType` as a required field
- [[AuthHelper]] — `GetAuthId(AuthType, string)` incorporates the type into the MD5 key
