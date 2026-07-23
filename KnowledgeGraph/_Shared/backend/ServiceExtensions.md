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
- Configures `ForwardedHeadersOptions` (`XForwardedFor` + `XForwardedProto`), trusting only `IPAddress.Loopback`/`IPv6Loopback` — nginx terminates TLS and reverse-proxies to Kestrel over loopback in prod; this is what lets the app see the real client IP/scheme through that proxy.
- Configures CORS: `AllowAnyOrigin`, `AllowAnyMethod`, `AllowAnyHeader` (open policy for development).
- Registers as **Singleton**:
  - `MongoClientFactory` — connection pool
  - `ITokenService` → `TokenService`
  - `IDatabaseContext` → `MongoDbContext`
  - `IAuthService` → `AuthService`
  - `IPushNotificationService` → `PushNotificationService` — safe no-op when `Firebase:ServiceAccountKeyPath` doesn't point at a real file yet (see [[../../05_Conversation/backend/PushNotificationService|PushNotificationService]])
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
1. `UseForwardedHeaders()` — trust `X-Forwarded-Proto`/`-For` from the loopback reverse proxy in prod
2. `UseCors()` — must be before auth
3. `UseRateLimiter()` — reject before auth work
4. `UseAuthentication()` — JWT validation
5. `UseMiddleware<RequestContextMiddleware>()` — populate `TellMe.*`
6. `UseAuthorization()` — policy enforcement
7. `MapControllers()` — route to endpoints
8. `MapHub<ChatHub>("/hubs/chat")` — mounts the SignalR chat hub

**No `UseHttpsRedirection`/`UseHsts`.** Kestrel only ever speaks plain HTTP — in dev directly (`http://localhost:7000`), in prod behind nginx which terminates TLS and proxies to Kestrel over loopback. The API itself never redirects or enforces HTTPS.

## Dependencies

- [[RequestContextMiddleware]]
- [[IAuthService]], [[ITokenService]], [[IDatabaseContext]]
- [[MongoClientFactory]], [[MongoDbContext]]
- [[IOAuthProvider]], [[IOAuthProviderFactory]]
- [[GoogleOAuthProvider]], [[OAuthProviderFactory]]
- [[../../05_Conversation/backend/IPushNotificationService|IPushNotificationService]], [[../../05_Conversation/backend/PushNotificationService|PushNotificationService]]
