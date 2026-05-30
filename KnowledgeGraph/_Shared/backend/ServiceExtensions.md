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
- Registers `AddSignalR()` — enables the `ChatHub` WebSocket endpoint.
- Configures CORS: `AllowAnyOrigin`, `AllowAnyMethod`, `AllowAnyHeader` (open policy for development).
- Registers as **Singleton**:
  - `MongoClientFactory` — connection pool
  - `ITokenService` → `TokenService`
  - `IDatabaseContext` → `MongoDbContext`
  - `IAuthService` → `AuthService`
- **OAuth provider pipeline** (registered in this order):
  - `HttpClient<GoogleOAuthProvider>` — typed `HttpClient` for token-info calls
  - `IOAuthProvider` → `GoogleOAuthProvider` — concrete provider (add new providers here)
  - `IOAuthProviderFactory` → `OAuthProviderFactory` — resolves provider by name

### `AddAuthentication(WebApplicationBuilder)`
Reads `Jwt:Secret`, `Jwt:Issuer`, `Jwt:Audience` from `IConfiguration` and configures JWT Bearer with:
- Validates: Issuer, Audience, Lifetime, IssuerSigningKey
- `ClockSkew = TimeSpan.Zero` — no grace period on expiry
- **`OnMessageReceived` event** — WebSocket handshakes cannot carry custom headers, so SignalR passes the token as `?access_token=` on the hub URL. This handler reads that query parameter when the request path starts with `/hubs` and injects it as the bearer token.

### `AddAuthorization(WebApplicationBuilder)`
Adds an `"AdminOnly"` policy (`RequireRole("Admin")`). Not currently applied to any endpoint.

### `AddRateLimiting(WebApplicationBuilder)`
`"login"` policy — **Fixed Window**, 5 requests per minute, partitioned per remote IP. `QueueLimit = 0` (no queuing — reject immediately). Applied to `POST /api/auth/signin/oauth` and `POST /api/auth/refresh`.

### `UseApplicationServices(WebApplication)`
Registers middleware in this order:
1. `UseCors()` — must be before auth
2. `UseRateLimiter()` — reject before auth work
3. `UseAuthentication()` — JWT validation
4. `UseMiddleware<RequestContextMiddleware>()` — populate `TellMe.*`
5. `UseAuthorization()` — policy enforcement
6. `MapControllers()` — route to endpoints
7. `MapHub<ChatHub>("/hubs/chat")` — mounts the SignalR chat hub

## Dependencies

- [[RequestContextMiddleware]]
- [[IAuthService]], [[ITokenService]], [[IDatabaseContext]]
- [[MongoClientFactory]], [[MongoDbContext]]
- [[IOAuthProvider]], [[IOAuthProviderFactory]]
- [[GoogleOAuthProvider]], [[OAuthProviderFactory]]
