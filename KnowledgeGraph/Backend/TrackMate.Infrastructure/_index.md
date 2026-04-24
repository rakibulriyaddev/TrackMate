---
title: TrackMate.Infrastructure/
type: index
---

# TrackMate.Infrastructure/

Implements the contracts defined in `TrackMate.Application`. Contains all external-system access: MongoDB and JWT/crypto operations.

| Folder | Purpose |
|--------|---------|
| [[MongoDB/_index\|MongoDB/]] | `MongoClientFactory` (connection pool) + `MongoDbContext` (IDatabaseContext impl) |
| [[Services/_index\|Services/]] | `AuthService` (registration/login/refresh) + `TokenService` (JWT + random tokens) |
