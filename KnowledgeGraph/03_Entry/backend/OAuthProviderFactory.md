---
title: OAuthProviderFactory.cs
type: file
cs_path: TrackMate.Infrastructure/OAuth/OAuthProviderFactory.cs
---

# OAuthProviderFactory.cs

## Purpose

Implements `IOAuthProviderFactory`. Receives all registered `IOAuthProvider` implementations via constructor injection and resolves them by name at runtime. Adding a new provider only requires registering it in DI — no code change needed here.

## Key Class

**`OAuthProviderFactory : IOAuthProviderFactory`**

### `GetProvider(string providerName)`
Searches `_providers` (the DI-injected enumerable) for a provider whose `ProviderName` matches `providerName` case-insensitively. Throws `NotSupportedException` if no match is found.

## Notes

The `IEnumerable<IOAuthProvider>` injection pattern means `ServiceExtensions` can register multiple `IOAuthProvider` singletons and they all land here automatically — the factory is a zero-maintenance dispatch table.

## Dependencies

- [[IOAuthProviderFactory]] — interface
- [[IOAuthProvider]] — resolved type
- Registered in [[ServiceExtensions]]
- Consumed by [[AuthService]]
