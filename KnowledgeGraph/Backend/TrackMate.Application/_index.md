---
title: TrackMate.Application/
type: index
---

# TrackMate.Application/

Interface contracts (no implementation). The Application layer defines what the infrastructure must provide — `TrackMate.Infrastructure` implements these; `TrackMate.Api` consumes them via DI.

| File | Purpose |
|------|---------|
| [[Interfaces/IAuthService\|Interfaces/IAuthService]] | Auth operations (register, login, refresh) |
| [[Interfaces/IDatabaseContext\|Interfaces/IDatabaseContext]] | Generic MongoDB persistence (save, get by ID, get all) |
| [[Interfaces/ITokenService\|Interfaces/ITokenService]] | JWT access token + opaque refresh token generation |
