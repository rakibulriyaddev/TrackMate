# TrackMate

A real-time location-sharing and group chat mobile app.

## Tech Stack

| Layer | Technology |
|-------|-----------|
| Backend | ASP.NET Core 8, MongoDB, JWT + refresh token auth, SignalR |
| Frontend | Flutter 3, Riverpod, GoRouter, Dio |

## Features

- **Authentication** — register/login with PBKDF2-hashed passwords; JWT + refresh token issuance and silent renewal
- **Friend & Group Management** — user search, direct messages, group creation and member management
- **Real-Time Chat** — messages delivered instantly via SignalR WebSocket push (no polling)
- **Live Location Sharing** — background GPS upload every 30 s; group member positions visible on an in-app map

## Architecture

```
Flutter Client (Riverpod + GoRouter + Dio)
        │  HTTPS/REST  (auth, social, chat HTTP)
        │  WebSocket/SignalR  (/hubs/chat — real-time message push)
        ▼
ASP.NET Core 8 API (JWT Bearer + SignalR)
        │
        ▼
MongoDB (upsert-first, deterministic MD5 IDs)
```

### Key Design Patterns

| Pattern | Detail |
|---------|--------|
| Deterministic IDs | MD5 checksums on composite keys eliminate secondary indexes |
| Ambient Request Context | `TellMe` static accessor provides caller identity anywhere in the request pipeline |
| Shared Dio Instance | All API clients inherit JWT headers and 401 auto-refresh from `auth_api_client` |
| Upsert-First Persistence | All MongoDB writes use `ReplaceOne(IsUpsert=true)` — no separate insert/update path |
| Real-Time Messaging | `ChatHub` auto-joins clients to their conversation groups; Flutter appends incoming `NewMessage` events without re-fetching |
| Centralised Location Upload | A single `LocationUploadService` (started by `HomeScreen`) uploads GPS every 30 s for the lifetime of the session |

## User Flow

```
Native Splash
    └─► Location Permission gate
            └─► Login / Register  (JWT issued)
                    └─► Home  (conversation list, friends, groups)
                            ├─► Conversation  (Chat tab — SignalR)
                            │       └─► Map tab  (30 s member-location poll)
                            └─► [background] LocationUploadService  (30 s GPS push)
```

## Running Locally

**Backend**
```bat
run-api.bat
```

**Frontend** (Android)
```bat
run-client.bat
```

> Requires an Android device or emulator connected via ADB. The Flutter client targets Android; web support has been removed.

## Project Structure

```
TrackMate/
├── Api/            # ASP.NET Core 8 backend
├── Client/         # Flutter 3 frontend
├── KnowledgeGraph/ # Feature-by-feature architecture notes (Obsidian)
├── run-api.bat
└── run-client.bat
```

Detailed notes on each feature (backend + frontend together) live in `KnowledgeGraph/` — see `KnowledgeGraph/_index.md` for the full feature map.
