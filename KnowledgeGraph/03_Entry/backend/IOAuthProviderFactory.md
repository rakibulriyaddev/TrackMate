---
title: IOAuthProviderFactory.cs
type: file
cs_path: TrackMate.Application/Interfaces/IOAuthProviderFactory.cs
---

# IOAuthProviderFactory.cs

## Purpose

Factory contract for resolving an `IOAuthProvider` by its string name. Decouples `AuthService` from any specific provider implementation — adding a new provider requires only registering it in DI and it becomes automatically available.

## Key Interface

**`IOAuthProviderFactory`**

| Member | Type | Description |
|--------|------|-------------|
| `GetProvider(string providerName)` | `IOAuthProvider` | Returns the matching provider (case-insensitive); throws `NotSupportedException` if none found |

## Dependencies

- [[IOAuthProvider]] — returned type
- Implemented by [[OAuthProviderFactory]]
- Consumed by [[AuthService]]
