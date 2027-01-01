# TrackMate

A real-time location-sharing and group chat mobile app.

> For AI-agent/contributor conventions see [CLAUDE.md](CLAUDE.md); architecture detail lives in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## Tech Stack

| Layer | Technology |
|-------|-----------|
| Backend | ASP.NET Core 10, MongoDB, JWT + refresh token auth, SignalR |
| Frontend | Kotlin, Jetpack Compose, Hilt, Retrofit/OkHttp |

## Features

- **Authentication** — Google OAuth sign-in; JWT + rotating refresh token issuance and silent renewal
- **Friend & Group Management** — user search, direct messages, group creation and member management
- **Real-Time Chat** — messages delivered instantly via SignalR WebSocket push (no polling); voice messages (hold to record, waveform playback, 1×–2× speed, listened indicator); swipe a message to reply inline; edit or delete your own messages; emoji reactions; @mentions in groups; Google Chat-style threads
- **Push Notifications** — FCM push for new chat messages when the app isn't in the foreground on that conversation, plus "mentioned you" and thread-reply notifications
- **Live Location Sharing** — background GPS upload every 30 s; group member positions visible on an in-app map; locations encrypted at rest (AES-256-GCM)
- **Abuse protection** — per-user rate limits on sending messages, message actions and location upload; per-IP limits on sign-in and token refresh; refresh tokens stored only as hashes
- **Light & Dark Theme** — one navy design system with teal chat (Manrope type, shared components) that follows the system light/dark setting

## Architecture

```
Native Android Client (Kotlin, Jetpack Compose)
        │  HTTPS/REST  (auth, social, chat HTTP)
        │  WebSocket/SignalR  (/hubs/chat — real-time message push)
        ▼
ASP.NET Core 10 API (JWT Bearer + SignalR)
        │
        ▼
MongoDB (upsert-first, deterministic MD5 IDs)
```

### Key Design Patterns

| Pattern | Detail |
|---------|--------|
| Deterministic IDs | MD5 checksums on composite keys eliminate secondary indexes |
| Ambient Request Context | `TellMe` static accessor provides caller identity anywhere in the request pipeline |
| Shared Auth Plumbing | All authenticated Retrofit APIs share one OkHttp client — `AuthInterceptor` adds the Bearer header, `TokenAuthenticator` handles 401 → refresh → retry |
| Upsert-First Persistence | All MongoDB writes use `ReplaceOne(IsUpsert=true)` — no separate insert/update path; fields concurrent writers touch use atomic `$inc`/`$addToSet`/`$set` (incl. compare-and-set) instead |
| Encrypted Locations | `UserLocation` coordinates are AES-256-GCM-encrypted; all access goes through `ILocationStore` |
| Real-Time Messaging | `ChatHub` auto-joins clients to their conversation groups; the native client appends incoming `NewMessage` events without re-fetching |
| Centralised Location Upload | A single `LocationUploadService` (started by `HomeScreen`) uploads GPS every 30 s for the lifetime of the session |

## User Flow

```
Native Splash
    └─► Location Permission gate
            └─► Google Sign-In  (JWT issued)
                    └─► Home  (conversation list, friends, groups)
                            ├─► Conversation  (Chat tab — SignalR)
                            │       ├─► Thread  (replies under one message)
                            │       └─► Map tab  (30 s member-location poll)
                            └─► [background] LocationUploadService  (30 s GPS push)
```

## Download

[Download the latest release APK](https://trackmate.ttzs.live/downloads/trackmate-2.17.0.apk) (Android, arm64-v8a)

## Running Locally

**Backend**
```bat
run-api.bat
```

**Frontend** (Android)
```bat
run-client.bat
```

> Requires an Android device or emulator connected via ADB. Native Android client (Kotlin/Compose); no web/iOS target.

## Project Structure

```
TrackMate/
├── Api/                   # ASP.NET Core 10 backend
├── Client/android-native/ # Kotlin/Compose Android client
├── docs/                  # Architecture, coding standards, decisions, workflows
├── run-api.bat
└── run-client.bat
```

Architecture, conventions, and rationale live in `docs/` — see [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for the full feature map.
