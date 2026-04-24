---
title: ServiceExtensions.cs
type: file
cs_path: TrackMate.Api/Extensions/ServiceExtensions.cs
---

# ServiceExtensions.cs

## Purpose

All DI registration and middleware pipeline configuration in one place, split into focused extension methods called from `Program.cs`.

## Extension Methods

### `AddApplicationServices(WebApplicationBuilder)`
- Registers `AddControllers()`.
- Configures CORS: `AllowAnyOrigin`, `AllowAnyMethod`, `AllowAnyHeader` (open policy for development).
- Registers as **Singleton**:
  - `MongoClientFactory` — connection pool
  - `ITokenService` → `TokenService`
  - `IAuthService` → `AuthService`
  - `IDatabaseContext` → `MongoDbContext`

### `AddAuthentication(WebApplicationBuilder)`
Reads `Jwt:Secret`, `Jwt:Issuer`, `Jwt:Audience` from `IConfiguration` and configures JWT Bearer with:
- Validates: Issuer, Audience, Lifetime, IssuerSigningKey
- `ClockSkew = TimeSpan.Zero` — no grace period on expiry

### `AddAuthorization(WebApplicationBuilder)`
Adds an `"AdminOnly"` policy (`RequireRole("Admin")`). Not currently applied to any endpoint.

### `AddRateLimiting(WebApplicationBuilder)`
`"login"` policy — **Fixed Window**, 5 requests per minute, partitioned per remote IP. `QueueLimit = 0` (no queuing — reject immediately). Applied to `POST /api/auth/login/username-password` and `POST /api/auth/refresh`.

### `UseApplicationServices(WebApplication)`
Registers middleware in this order:
1. `UseCors()` — must be before auth
2. `UseRateLimiter()` — reject before auth work
3. `UseAuthentication()` — JWT validation
4. `UseMiddleware<RequestContextMiddleware>()` — populate `TellMe.*`
5. `UseAuthorization()` — policy enforcement
6. `MapControllers()` — route to endpoints

## Dependencies

- [[../Middleware/RequestContextMiddleware]]
- [[../../TrackMate.Application/Interfaces/IAuthService]]
- [[../../TrackMate.Application/Interfaces/IDatabaseContext]]
- [[../../TrackMate.Application/Interfaces/ITokenService]]
- [[../../TrackMate.Infrastructure/MongoDB/MongoClientFactory]]
- [[../../TrackMate.Infrastructure/MongoDB/MongoDbContext]]
- [[../../TrackMate.Infrastructure/Services/AuthService]]
- [[../../TrackMate.Infrastructure/Services/TokenService]]
