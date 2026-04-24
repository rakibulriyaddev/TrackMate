---
title: TrackMate.Api/
type: index
---

# TrackMate.Api/

Presentation layer — hosts the HTTP endpoints and wires up all services.

## Files

| File | Purpose |
|------|---------|
| [[Program\|Program]] | Entry point — calls extension methods to build and run the host |
| [[Controllers/AuthController\|Controllers/AuthController]] | Register, login, refresh token |
| [[Controllers/ChatController\|Controllers/ChatController]] | Get messages, send message, mark as read |
| [[Controllers/SocialController\|Controllers/SocialController]] | Conversations, groups, member management, user search, location |
| [[Extensions/ServiceExtensions\|Extensions/ServiceExtensions]] | All `builder.*` and `app.*` extension methods |
| [[Middleware/RequestContextMiddleware\|Middleware/RequestContextMiddleware]] | Populates `TellMe` from JWT claims after authentication |
