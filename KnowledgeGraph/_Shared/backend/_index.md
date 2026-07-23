---
title: _Shared/backend/
type: index
---

# _Shared / backend

ASP.NET Core infrastructure: DI registration, middleware pipeline, MongoDB connection, ambient request context, and domain-level utilities shared across all features.

## Files

| Name | Purpose |
|------|---------|
| [[ServiceExtensions]] | Registers all services, JWT bearer, MongoDB, Scalar/OpenAPI; defines middleware pipeline order |
| [[RequestContextMiddleware]] | Extracts JWT claims into `TellMe` ambient context on every request |
| [[RequestContext]] | POCO holding `UserId` and `Username` for the current request |
| [[TellMe]] | `AsyncLocal<RequestContext>` static accessor — provides caller identity without constructor injection |
| [[IDatabaseContext]] | Interface: typed MongoDB collection accessors |
| [[MongoDbContext]] | Implementation of `IDatabaseContext` — collection factory wrapping `IMongoDatabase` |
| [[MongoClientFactory]] | Singleton `MongoClient` with connection pool; registered via `AddSingleton` |
| [[ChecksumExtension]] | MD5-based deterministic ID generation (`ToMd5()` extension on `string`) |
| [[StringExtension]] | General string utilities used across controllers and services |
| [[RepositoryItem]] | Generic base class for MongoDB documents (`Id`, serialization helpers) |
| [[appsettings]] | Root API configuration — Google `WebClientId`, JWT settings, logging |
| [[AppController]] | `GET /api/app/version` (deploy-check only, no auth) + `POST /api/app/authenticate` (app's cold-start auth decision — validates/refreshes tokens) |

## Key Design Decisions

### Middleware order
```
UseHttpsRedirection
→ UseAuthentication
→ UseAuthorization
→ UseMiddleware<RequestContextMiddleware>   ← populates TellMe after auth
→ MapControllers
```

### TellMe ambient context
`RequestContextMiddleware` sets `TellMe.Current = new RequestContext(userId, username)` after JWT validation. Any service or controller can then read `TellMe.Current.UserId` without needing it injected via parameters — avoids threading `userId` through every method signature.

### Deterministic IDs
`ChecksumExtension.ToMd5()` turns a deterministic string key (e.g., `"UsernamePassword:{username}"` or sorted user IDs) into a short hex ID. This removes the need for secondary indexes on business keys.
