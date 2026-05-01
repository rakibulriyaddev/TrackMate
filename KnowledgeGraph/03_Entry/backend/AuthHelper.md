---
title: AuthHelper.cs
type: file
cs_path: TrackMate.Domain/Helpers/AuthHelper.cs
---

# AuthHelper.cs

## Purpose

Single helper method that generates the deterministic MongoDB document ID for an `AuthModel` record. Centralised here so `AuthService` and controllers always produce the same ID for the same auth type + identifier combination.

## Method

```csharp
public static string GetAuthId(AuthType authType, string identifier)
    => $"{authType}/{identifier}".ChecksumId();
```

**Example:** `GetAuthId(AuthType.UsernamePassword, "alice")` → MD5 of `"UsernamePassword/alice"` as a lowercase hex string.

This makes `AuthModel` lookup O(1): given a username, compute the ID and do a direct `GetItemByIdAsync` rather than scanning the collection.

## Dependencies

- [[../Extensions/ChecksumExtension]] — `ChecksumId()`
- [[../Models/AccountModel]] — `AuthType` enum
