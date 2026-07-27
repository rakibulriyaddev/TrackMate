# Architecture

TrackMate — real-time location-sharing and group chat mobile app.
- **Backend**: ASP.NET Core 10, MongoDB, Google OAuth + JWT/refresh-token auth, SignalR.
- **Frontend**: Flutter 3, Riverpod, GoRouter, Dio.

```
Flutter Client (Riverpod + GoRouter + Dio)
        │  HTTPS/REST (auth, social, chat HTTP)
        │  WebSocket/SignalR (/hubs/chat — real-time message push)
        ▼
ASP.NET Core API (JWT Bearer + SignalR)
        │
        ▼
MongoDB (upsert-first, deterministic MD5 IDs)
```

Backend is four-project layered: `TrackMate.Api` (controllers, hubs, DI/middleware wiring) → `TrackMate.Application` (interfaces only) → `TrackMate.Infrastructure` (Mongo, OAuth, service implementations) → `TrackMate.Domain` (models, DTOs, helpers, no dependency on the others).

Client is feature-first: `lib/features/<feature>/{data,domain,presentation}`, plus `lib/core/` (router, providers, constants, shared services) and `lib/shared/` (shared widgets).

## Feature Map

| Feature | User Journey |
|---------|-------------|
| Startup | Native splash → Flutter init → DI wiring |
| Location Permission | Blocking again, app-lifetime: splash gates on it (after the update/auth check, before home/login), and `LocationStatusMonitor` re-prompts Android's native "Location Accuracy" dialog any time the OS service toggle goes off during the session (see "Location awareness" diagram under Shared Infrastructure). Gate hard-requires `LocationPermission.always` — `whileInUse` does not satisfy it, since the background foreground service must keep uploading while the app is minimized/closed; Android only shows the inline "Allow all the time" upgrade dialog once, so a `whileInUse` grant routes to `openAppSettings()` instead of re-prompting. Supersedes the prior "never blocks app entry" non-blocking design. |
| Entry (Google Sign-In) | OAuth-only auth; account auto-created on first sign-in; JWT + refresh token issued |
| Home | Conversation list, friend management, groups |
| Conversation (Chat) | Direct & group messaging; real-time delivery via SignalR |
| Live Map | Member locations; 30 s poll (MapTab) / 30 s push (LocationUploadService) |

> Per-feature deep-dive notes (screen-by-screen, class-by-class) previously lived in `KnowledgeGraph/`. As each feature is migrated into this doc set, its section replaces the old KG folder below — see migration status at the bottom of this file.

## Key Cross-Cutting Patterns

### Deterministic IDs
`ChecksumExtension.ToMd5()` (`Api/TrackMate.Domain/Extesnsions/ChecksumExtension.cs` — folder name is misspelled in the actual repo, leave it as-is) turns a deterministic composite key into a short hex ID (MD5 checksum) instead of using `ObjectId`/GUID — eliminates the need for secondary unique indexes on business keys. A model overrides `RepositoryItem.GetId()` to return that composite key, e.g. `UserConversation.GetId()` → `$"{UserId}/{ConversationId}".ChecksumId()`. See the decision record in [DECISIONS.md](DECISIONS.md).

### Upsert-First Persistence
All MongoDB writes use `ReplaceOneAsync(filter, item, new ReplaceOptions{IsUpsert=true})` — no separate insert/update distinction. `MongoDbContext.SaveItemAsync` always does `item.Id = item.GetItemId()` then that same `ReplaceOneAsync` call, for both insert and update.

### Ambient Request Context (`TellMe`)
Caller identity (`UserId`, `Username`) is exposed via a static `AsyncLocal<RequestContext>` accessor (`TellMe`, `Api/TrackMate.Domain/Context/TellMe.cs`), populated by `RequestContextMiddleware` (`Api/TrackMate.Api/Middleware/RequestContextMiddleware.cs`) right after authentication — avoids threading the current-user ID through every service/repository method signature. Middleware order matters: `UseHttpsRedirection` → `UseAuthentication` → `UseAuthorization` → `UseMiddleware<RequestContextMiddleware>` → `MapControllers`.

### OAuth-Only Auth, Pluggable Providers
Google Sign-In only, no password auth. `IOAuthProviderFactory` maps a provider name to an `IOAuthProvider` — adding a provider means registering another implementation, not touching `AuthService`. Refresh tokens are opaque, DB-stored, and rotated one-time-use; both `signin/oauth` and `refresh` sit behind a 5/min-per-IP rate limit.

### Real-Time Messaging via SignalR
`ChatHub` joins each connection to a single group named after its own `UserId` (a personal channel, not a per-conversation group — avoids a gap where conversations created after connecting were invisible to that socket); `ChatController.SendMessage`/`SocialController` resolve a message's recipient `UserId`s and broadcast `NewMessage` to `Clients.Groups(recipientIds)` after each save. Flutter receives events via `SignalRService` and appends to `MessagesNotifier` without re-fetching; reconnects re-read the access token live from secure storage (not a value frozen at connect time) and are capped at 3 auto-retries. Since WebSocket handshakes can't carry custom headers, the JWT travels as `?access_token=` on the hub URL.

### Centralised Background Location Upload
Location uploads run via an Android foreground service (`flutter_foreground_task`), not a plain in-process timer — `LocationUploadService` (`Client/trackmate/lib/core/services/location_upload_service.dart`, started by `HomeScreen`) starts/stops the service as `locationAvailableNotifier` changes, but the actual GPS-fetch/upload tick runs in `LocationTaskHandler` (`location_task_handler.dart`), a separate isolate with its own auth-aware Dio client built by reading tokens straight from secure storage (mirrors `AuthRepository`'s refresh flow, since the main isolate's interceptor isn't reachable from here). This keeps location pushing every 30 s (`PUT /api/social/location`) while the app is minimized or fully closed, not just foregrounded. Requires `ACCESS_BACKGROUND_LOCATION` + `FOREGROUND_SERVICE`/`FOREGROUND_SERVICE_LOCATION` manifest permissions; `location_status_service` requests background ("Allow all the time") access via a second `requestPermission()` call once foreground access is granted, since Android won't bundle both into one prompt. Replaces an earlier per-tab timer that lived inside `MapTab`, then a simple app-lifetime `Timer.periodic` in the main isolate. See [DECISIONS.md](DECISIONS.md).

## Features

### Startup
First moments of the app lifecycle — native splash, Flutter widget tree bootstrap, ASP.NET Core service pipeline init. No user interaction; goal is to reach home as fast as possible while still guaranteeing location is on before handoff (see Location Permission below).

- **Backend**: `Program.cs` is a thin entry point — delegates entirely to `ServiceExtensions` (see Shared Infrastructure below) then runs the app. Scalar UI replaces Swagger for API docs.
- **Frontend**: `main()`'s `RootApp` initializes the Riverpod `ProviderScope`, starts the app-lifetime location monitor, and owns the persistent update overlay, then hands off to `SplashScreen`. Splash is self-contained: it fetches version+auth info itself (`app_version_service`), sets GoRouter's initial route (home/login) on success, shows a retry banner on failure (a real server response is mandatory — the app never guesses home vs. login), then blocks on any pending update dialog, then blocks again on `_waitForLocationReady()` until `locationAvailableNotifier` is true, before fading into `App`. Earlier `startup_gate`/`location_gate` widgets were removed — their responsibilities folded into `SplashScreen`; location-gating was later removed entirely, then reinstated once "location must be on for the app's entire session" became the explicit product decision (the app's core feature is sharing where you are). This re-supersedes the [DECISIONS.md](DECISIONS.md) "Location awareness made non-blocking except on Map" entry — splash now blocks on both the auth/version check and location.

### Entry (Google Sign-In)
OAuth-only auth, `/api/auth` endpoints. A user with no valid token lands here; account is created automatically on first sign-in. On success, GoRouter redirects to Home.

- **Backend**: `AuthController` exposes `POST /signin/oauth` and `POST /refresh`. `AuthService.SignInWithOAuthAsync` resolves the provider via `IOAuthProviderFactory` → `IOAuthProvider.VerifyTokenAsync` (only `GoogleOAuthProvider` implemented, verifies via Google's `tokeninfo` endpoint) → looks up `AuthModel` by a deterministic `authId` (MD5 of `"{authType}/{sub}"`) → creates or updates the account → `TokenService` issues an access token (JWT HS256, 1h expiry) + a cryptographically random refresh token. `POST /refresh` validates + revokes the old `RefreshTokenModel` and issues a new pair — refresh tokens are one-time-use, each refresh rotates the token. Adding a new OAuth provider only requires implementing `IOAuthProvider` and registering it in `ServiceExtensions` — the factory picks it up automatically.
- **Frontend**: `LoginScreen` is the sole auth entry point — a single "Continue with Google" button (the password form and separate Register screen were both removed). `AuthNotifier.signInWithOAuth()` → `AuthRepository` → `GoogleSignInProvider.getIdToken()` (native Google sign-in) → `AuthApiClient` posts to `/signin/oauth` → tokens persisted to `FlutterSecureStorage`. A 401 anywhere in the app triggers `AuthRepository._performRefresh()` (calls `/refresh`, stores new tokens, retries the original request) — this is the silent-refresh path the shared Dio interceptor relies on.

### Home
Main hub after login: conversation list, friend management, group creation/management, logout. `HomeScreen.initState` is the **bootstrap point for all real-time and background services** — starts `LocationUploadService` and connects the SignalR hub, both active for the lifetime of the home session.

- **Backend**: `SocialController` (`/api/social`) — friend search/requests, DM creation, group CRUD, member role management, proximity-based nearby-user discovery. Conversation IDs are deterministic MD5 of sorted participant IDs (O(1) DM lookup, no secondary index); group IDs are MD5 of `"group:{creatorId}:{timestamp}"`. Member locations live inside `GroupModel.Members[].Location`, updated via `PUT /api/social/groups/{id}/location`.
- **Frontend**: `HomeScreen` (conversation list, pull-to-refresh, logout), `AddConversationScreen` (search + start DM/group), `GroupManageScreen` (members/roles), all via `SocialApiClient` → `social_data_provider`.

### Conversation (Chat)
Real-time direct + group chat, delivered via SignalR WebSocket push (HTTP polling removed). `ConversationScreen` is a tab container: **Chat tab** (live messages) + **Map tab** (see Live Map below).

- **Backend**: `ChatController` (`/api/chat`) — `GET /messages` (cursor-paginated: `beforeOrder`/`limit` query params, returns `MessagesPageDto{Messages (ascending), HasMore, NextCursor}`, fetched newest-first internally then reversed for display), `POST /messages` (send + SignalR broadcast + FCM push), `PUT /read`. `ChatHub` (SignalR, `/hubs/chat`) groups each connection by `UserId` (personal channel, not per-conversation — see the SignalR pattern under Shared Infrastructure). Message IDs are deterministic MD5 of `"{conversationId}:{order}"` (prevents duplicate inserts on retry); unread count = `totalMessages - userLastReadOrder`. After the SignalR broadcast, `SendMessage` also sends an FCM push to other members via `IPushNotificationService`, wrapped in its own try/catch — push is best-effort and must never break message sending. Delivered/seen state is durable: `ChatHub.AckDelivered` persists onto `MessageModel.DeliveredTo` instead of a pure fire-and-forget relay, so a dropped connection no longer leaves a sender's tick stuck at "sent" forever. Live-pushed `NewMessage` payloads now include reply fields (`ReplyToId`, etc.), not just on the initial page fetch.
- **Frontend**: `chat_messages_provider` (`AsyncNotifierProvider`) loads the first page on open and exposes `loadMore()` for older pages via cursor pagination; `append()` inserts real-time SignalR messages without re-fetching. Messages queued while offline go through `chat_outbox_service`, a disk-persisted send queue that survives an app kill and retries queued sends when `SignalRService.onReconnected` fires. On SignalR reconnect, the client also refetches messages/conversation-list to pick up any delivered/read state missed while disconnected. `ChatTab` subscribes to `SignalRService.onNewMessage` filtered by conversation. Swiping a message row (`_SwipeToReplyRow`, Messenger-style single-direction drag) sets it as `_replyTarget`, shown as a preview bar above the composer. Push notifications: `PushNotificationService` shows a local notification unless the target conversation is the one currently on-screen (`ActiveConversationTracker`); tap clears the tray and opens Home (`rootNavigatorKey` → `HomeRoutes.home`), not the specific conversation — a direct deep-link into `ConversationScreen` from just a conversation ID (no `Conversation` object) broke the title/avatar and back-navigation.

### Live Map
Live location sharing inside a group conversation — the second tab in `ConversationScreen`. Polls member positions every 30 s; offers in-app OSRM-based navigation (route + ETA drawn on the map, no Google Maps handoff). Own-position upload is handled globally by `LocationUploadService`, not by this tab.

- **Backend**: `UserLocation` (one document per user, `Id = userId` — upsert by primary key, zero index overhead) plus `LocationDto` embedded in `GroupMemberDto` so the client gets positions in the same group fetch. The upsert endpoint lives on `SocialController` (`PUT /api/social/groups/{id}/location`), since location updates are part of the group lifecycle.
- **Frontend**: `MapTab` — `flutter_map` view, `Timer(30s)` polls `SocialApiClient.getGroup()`/`getDmLocation()` and updates pins. Tapping "Navigate" fetches a driving route from the public OSRM demo server (`router.project-osrm.org`, no API key) and draws it as a polyline with a distance/ETA banner.

## Shared Infrastructure

Cross-cutting plumbing used by every feature — nothing here is specific to a single user flow.

### Backend (`Api/`)

| Component | Purpose |
|---|---|
| `ServiceExtensions` | Registers all services, JWT bearer, MongoDB, Scalar/OpenAPI; defines middleware pipeline order |
| `RequestContextMiddleware` | Extracts JWT claims into `TellMe` ambient context on every request |
| `RequestContext` | POCO holding `UserId` and `Username` for the current request |
| `TellMe` | `AsyncLocal<RequestContext>` static accessor — provides caller identity without constructor injection |
| `IDatabaseContext` | Interface: typed MongoDB collection accessors |
| `MongoDbContext` | Implementation of `IDatabaseContext` — collection factory wrapping `IMongoDatabase` |
| `MongoClientFactory` | Singleton `MongoClient` with connection pool; registered via `AddSingleton` |
| `ChecksumExtension` | MD5-based deterministic ID generation (`ToMd5()` extension on `string`) |
| `StringExtension` | General string utilities used across controllers and services |
| `RepositoryItem` | Generic base class for MongoDB documents (`Id`, serialization helpers) |
| `appsettings` | Root API configuration — Google `WebClientId`, JWT settings, logging |
| `AppController` | `GET /api/app/version` (deploy-check only, no auth) + `POST /api/app/authenticate` (app's cold-start auth decision — validates/refreshes tokens) |

### Frontend (`Client/trackmate/lib/`)

| Component | Purpose |
|---|---|
| `app` | Root `MaterialApp.router` widget — wires `GoRouter` and `AppTheme` |
| `app_router` | GoRouter configuration; auth-redirect guard watching `authStateProvider` |
| `api_constants` | Base URL and all endpoint path constants |
| `app_theme` | Material 3 `ThemeData` — light theme only |
| `error_utils` | Extracts user-friendly error messages from `DioException` and server responses |
| `geo_utils` | Straight-line (haversine) distance + formatting — shared by the map tab and DM distance subtitle |
| `validators` | Form field validators: required, email, min-length, password match |
| `app_scaffold` | Shared `Scaffold` wrapper with consistent `AppBar` styling |
| `loading_button` | `ElevatedButton` that shows a `CircularProgressIndicator` while `isLoading` |
| `app_providers` | Root-level Riverpod `ProviderScope` overrides (used in tests and `main()`) |
| `signal_r_service` | Wraps `signalr_netcore` `HubConnection`; exposes `Stream<ChatMessage>` for real-time messages |
| `signal_r_provider` | Riverpod providers that manage `SignalRService` lifecycle and auto-connect on auth state |
| `location_upload_service` | Starts/stops the Android foreground service that keeps GPS uploads running while the app is minimized/closed; started by `HomeScreen` on mount |
| `location_task_handler` | Foreground-service isolate — runs the actual 30-s GPS-fetch/upload tick (`PUT /api/social/location`) independent of the main Flutter engine's lifecycle |
| `chat_outbox_service` | Disk-persisted offline send queue for chat messages — survives app kill, retries queued sends when `SignalRService.onReconnected` fires |
| `location_status_service` | App-lifetime location awareness (`locationAvailableNotifier`, `attemptEnableLocation()`); started by `main.dart`, gates `SplashScreen` before handoff; re-prompts Android's native "Location Accuracy" dialog (`location` package's `requestService()`) whenever the service toggle goes off, guarded against overlapping calls |
| `app_version_service` | Fetches frontend (`pubspec.yaml`) version + calls `/api/app/authenticate` — the app's cold-start auth decision, combined with the backend version string |
| `update_checker` | Compares app vs. backend version (major.minor only); holds `updateSeverityNotifier` and `updateLatestVersionNotifier` (the version string the download URL is built from) |
| `update_dialog` | `UpdateOverlay` widget — renders the update prompt, drives the in-app download/install progress UI |
| `update_downloader` | Downloads the update APK in-app via `Dio` — URL built at runtime from `updateLatestVersionNotifier` via `ApiConstants.apkDownloadUrlForVersion()`, not a fixed constant — and hands off to `open_filex` for install |
| `build_gradle` | Android/Gradle build config — signing, `applicationId`, arm64-v8a-only native library restriction |
| `android_manifest` | App-level `AndroidManifest.xml` — permissions, main activity, FCM default-notification-channel meta-data |
| `pubspec` | Project manifest — version, all dependencies |

**Shared Dio instance chain**
```
AuthApiClient.dio   ← one Dio instance with base URL + JWT interceptor
        ↓ shared
SocialApiClient (Home)   uses same Dio → inherits headers + 401 auto-refresh
ChatApiClient (Conversation)   uses same Dio → inherits headers + 401 auto-refresh
```

**Real-time & background services**
```
signal_r_provider
    ↓ signalRServiceProvider    singleton HubConnection
    ↓ signalRConnectionProvider watches authStateProvider → connect/disconnect

location_upload_service
    ↓ locationUploadServiceProvider   starts/stops flutter_foreground_task service
    └─ started by HomeScreen.initState
    └─ actual tick runs in location_task_handler's isolate, ForegroundTaskEventAction.repeat(30000)
    └─ listens to locationAvailableNotifier: stops the service when false, restarts when true
```

**Location awareness (blocking again, app-lifetime)**
```
main.dart RootApp.initState → locationStatusMonitor.start()   (app-lifetime, independent of splash/routing)
    ↓ Geolocator.getServiceStatusStream() → recheck() + native prompt on ServiceStatus.disabled
    ↓ AppLifecycleState.resumed → recheck(); still unavailable → attemptEnableLocation()
    ↓
locationAvailableNotifier (ValueNotifier<bool>)
    └─ read by SplashScreen._waitForLocationReady() → blocks handoff to home/login until true

attemptEnableLocation() — shared fix-it action:
  checkPermission() → requestPermission() if denied (native chooser) → openAppSettings() if deniedForever
  → if granted but service off → location package's requestService() (native "Location Accuracy"
    dialog, same as Maps/other Play-services apps use — not the full Settings app)
  → recheck()
```

**GoRouter guard**
```
app_router
    ↓ watches authStateProvider
    ├─ unauthenticated → redirect to /login
    └─ authenticated   → allow through to /home, /conversation/:id, etc.
```

---

`KnowledgeGraph/` (the old per-feature doc vault) was fully migrated into this flat `docs/` set and removed — see the "Knowledge Graph reorganized" entry (superseded) in [DECISIONS.md](DECISIONS.md).
