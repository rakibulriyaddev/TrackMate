---
title: TellMe.cs
type: file
cs_path: TrackMate.Domain/Context/TellMe.cs
---

# TellMe.cs

## Purpose

A static ambient context that makes the authenticated caller's identity available anywhere in the call stack — controllers, services, helpers — without passing it as a parameter.

## Implementation

```csharp
private static readonly AsyncLocal<RequestContext?> _context = new();
```

`AsyncLocal<T>` stores a value per async execution context. Each HTTP request runs in its own context, so values set by the middleware don't bleed into other concurrent requests.

## API

| Member | Type | Description |
|--------|------|-------------|
| `Current` | `RequestContext?` | The full context object |
| `UserId` | `string?` | Shorthand for `Current?.UserId` |
| `Username` | `string?` | Shorthand for `Current?.Username` |
| `Email` | `string?` | Shorthand for `Current?.Email` |
| `Role` | `string?` | Shorthand for `Current?.Role` |
| `Populate(userId, username, email, role)` | `void` | Sets `_context.Value` — called by middleware |
| `Clear()` | `void` | Sets `_context.Value = null` — called in `finally` |

## Usage in Controllers

```csharp
var userId = TellMe.UserId;   // instead of injecting IHttpContextAccessor
```

## Lifecycle

Set by [[../../TrackMate.Api/Middleware/RequestContextMiddleware]] after JWT authentication, cleared in its `finally` block. Anonymous requests leave `TellMe.*` null.
