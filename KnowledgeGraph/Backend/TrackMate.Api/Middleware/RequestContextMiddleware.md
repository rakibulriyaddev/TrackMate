---
title: RequestContextMiddleware.cs
type: file
cs_path: TrackMate.Api/Middleware/RequestContextMiddleware.cs
---

# RequestContextMiddleware.cs

## Purpose

Bridges the ASP.NET Core `HttpContext` user identity (populated by JWT Bearer authentication) into the `TellMe` static ambient context so controllers can read caller details without constructor injection.

## How It Works

```
JWT Auth middleware validates token and sets HttpContext.User
  ↓
RequestContextMiddleware.InvokeAsync()
  ↓
TellMe.Populate(userId, username, email, role)  ← reads ClaimsPrincipal
  ↓
next(context)  ← controllers run with TellMe.* available
  ↓
TellMe.Clear()  ← always runs in finally block
```

**Claims read:**

| Claim name | `TellMe` property |
|-----------|------------------|
| `"UserId"` | `TellMe.UserId` |
| `"Username"` | `TellMe.Username` |
| `"Email"` | `TellMe.Email` |
| `"Role"` | `TellMe.Role` |

Only populates when `context.User.Identity?.IsAuthenticated == true`. Anonymous requests skip the `Populate` call — `TellMe.*` will be null.

`TellMe.Clear()` runs in a `finally` block to prevent context leakage between requests on the same thread pool thread.

## Position in Pipeline

Runs **after** `UseAuthentication()` (so claims are available) and **before** `UseAuthorization()` (so controllers are already populated when they execute).

## Dependencies

- [[../../TrackMate.Domain/Context/TellMe]]
