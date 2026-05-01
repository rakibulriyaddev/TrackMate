---
title: TrackMate Knowledge Graph
type: index
---

# TrackMate

A real-time location-sharing and group chat mobile app.

- **Backend**: ASP.NET Core 8, MongoDB, JWT auth
- **Frontend**: Flutter 3, Riverpod, GoRouter, Dio

Notes are organized **by feature** — each folder contains both the backend and frontend notes for that feature, so you can understand a full user flow without switching technology folders.

---

## Feature Map

| # | Feature | User Journey |
|---|---------|-------------|
| [[01_Startup/_index\|01_Startup]] | App bootstrap | Native splash → Flutter init → DI wiring |
| [[02_LocationPermission/_index\|02_LocationPermission]] | Location gate | Grant permission or block app with prompt |
| [[03_Entry/_index\|03_Entry]] | Login / Register | Authenticate; JWT + refresh token issued |
| [[04_Home/_index\|04_Home]] | Home | Conversation list, friend management, groups |
| [[05_Conversation/_index\|05_Conversation]] | Chat | Direct & group messaging with 5 s polling |
| [[06_Map/_index\|06_Map]] | Live Map | Member locations; 10 s fetch / 15 s push |
| [[_Shared/_index\|_Shared]] | Infrastructure | DI, MongoDB, GoRouter, Dio, theme, utils |

---

## Architecture Summary

```
Flutter Client (Riverpod + GoRouter + Dio)
        │  HTTPS/REST
        ▼
ASP.NET Core 8 API (JWT Bearer)
        │
        ▼
MongoDB (upsert-first, deterministic MD5 IDs)
```

### Key Cross-Cutting Patterns
- **Deterministic IDs**: MD5 checksums eliminate secondary indexes — see [[_Shared/backend/ChecksumExtension|ChecksumExtension]]
- **Ambient Request Context**: `TellMe` static accessor provides caller identity — see [[_Shared/backend/TellMe|TellMe]]
- **Shared Dio Instance**: All API clients inherit JWT headers + 401 auto-refresh from `auth_api_client` — see [[_Shared/frontend/app_router|app_router]]
- **Upsert-First Persistence**: All MongoDB writes use `ReplaceOne(IsUpsert=true)` — no separate insert/update distinction
