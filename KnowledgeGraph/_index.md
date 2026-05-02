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
| [[05_Conversation/_index\|05_Conversation]] | Chat | Direct & group messaging; real-time delivery via SignalR |
| [[06_Map/_index\|06_Map]] | Live Map | Member locations; 30 s poll (MapTab) / 30 s push (LocationUploadService) |
| [[_Shared/_index\|_Shared]] | Infrastructure | DI, MongoDB, GoRouter, Dio, theme, utils |

---

## Architecture Summary

```
Flutter Client (Riverpod + GoRouter + Dio)
        │  HTTPS/REST (auth, social, chat HTTP)
        │  WebSocket/SignalR (/hubs/chat — real-time message push)
        ▼
ASP.NET Core 8 API (JWT Bearer + SignalR)
        │
        ▼
MongoDB (upsert-first, deterministic MD5 IDs)
```

### Key Cross-Cutting Patterns
- **Deterministic IDs**: MD5 checksums eliminate secondary indexes — see [[_Shared/backend/ChecksumExtension|ChecksumExtension]]
- **Ambient Request Context**: `TellMe` static accessor provides caller identity — see [[_Shared/backend/TellMe|TellMe]]
- **Shared Dio Instance**: All API clients inherit JWT headers + 401 auto-refresh from `auth_api_client` — see [[_Shared/frontend/app_router|app_router]]
- **Upsert-First Persistence**: All MongoDB writes use `ReplaceOne(IsUpsert=true)` — no separate insert/update distinction
- **Real-Time Messaging via SignalR**: `ChatHub` auto-joins clients to their conversation groups; `ChatController.SendMessage` broadcasts `NewMessage` after each save; Flutter receives events via `SignalRService` and appends to `MessagesNotifier` without re-fetching — see [[05_Conversation/backend/ChatHub|ChatHub]], [[_Shared/frontend/signal_r_service|signal_r_service]]
- **Centralised Background Location Upload**: A single `LocationUploadService` (started by `HomeScreen`) uploads GPS coordinates every 30 s via `PUT /api/social/location`. Replaces the previous per-tab timer that lived inside `MapTab` — see [[_Shared/frontend/location_upload_service|location_upload_service]]
