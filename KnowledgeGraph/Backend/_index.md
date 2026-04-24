---
title: Backend/
type: index
---

# Backend/

ASP.NET Core 8 Web API using Clean Architecture (4 layers).

## Projects

| Project | Role | Purpose |
|---------|------|---------|
| [[TrackMate.Api/_index\|TrackMate.Api]] | Presentation | Controllers, middleware, DI wiring |
| [[TrackMate.Application/_index\|TrackMate.Application]] | Application | Interface contracts (no implementation) |
| [[TrackMate.Domain/_index\|TrackMate.Domain]] | Domain | Models, DTOs, extensions, helpers, request context |
| [[TrackMate.Infrastructure/_index\|TrackMate.Infrastructure]] | Infrastructure | MongoDB data access, Auth/Token services |

## Key Design Decisions

- **Deterministic IDs**: Conversation IDs are MD5 checksums of sorted user IDs (`$"dm/{id0}/{id1}".ChecksumId()`). Message IDs are `$"{conversationId}/{order}".ChecksumId()`.
- **Ambient request context**: `TellMe` static class backed by `AsyncLocal<RequestContext>` gives controllers caller identity without constructor injection.
- **Upsert-first persistence**: `IDatabaseContext.SaveItemAsync` always does a MongoDB `ReplaceOne` with `IsUpsert = true` — there is no separate insert/update.
- **Token rotation**: Refresh tokens are one-time use. Each refresh call revokes the old token and issues a new one.
- **Password hashing**: PBKDF2-SHA256, 100,000 iterations, 32-byte salt + 32-byte hash stored concatenated.

## Request Pipeline (in order)

```
CORS → RateLimiter → Authentication (JWT) → RequestContextMiddleware → Authorization → Controllers
```
