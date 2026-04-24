---
title: RequestContext.cs
type: file
cs_path: TrackMate.Domain/Context/RequestContext.cs
---

# RequestContext.cs

## Purpose

Immutable record holding the authenticated caller's identity claims for the duration of a single HTTP request.

## Class

**`RequestContext`**

| Property | Type | Source |
|----------|------|--------|
| `UserId` | `string?` | JWT claim `"UserId"` |
| `Username` | `string?` | JWT claim `"Username"` |
| `Email` | `string?` | JWT claim `"Email"` |
| `Role` | `string?` | JWT claim `"Role"` |

All properties use `init` — the object is set once by `TellMe.Populate()` and never mutated.

## Dependencies

- Populated by [[../../TrackMate.Api/Middleware/RequestContextMiddleware]]
- Accessed via [[TellMe]]
