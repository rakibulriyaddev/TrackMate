---
title: 01_Startup/backend/
type: index
---

# 01_Startup / backend

ASP.NET Core entry point and DI wiring. All service registrations, middleware ordering, and OpenAPI/Scalar configuration live here.

## Files

| Name | Purpose |
|------|---------|
| [[Program]] | Entry point — delegates entirely to `ServiceExtensions` then runs the app |

## Key Design Decisions
- Scalar UI replaces Swagger for API docs (registered in [[_Shared/backend/ServiceExtensions\|ServiceExtensions]])
- Middleware order: HTTPS → Auth → `RequestContextMiddleware` → Controllers (see [[_Shared/backend/RequestContextMiddleware\|RequestContextMiddleware]])
- JWT bearer config and MongoDB wiring are handled in [[_Shared/backend/ServiceExtensions\|ServiceExtensions]]
