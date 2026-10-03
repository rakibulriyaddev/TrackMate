# Architecture

TrackMate — real-time location-sharing and group chat mobile app.
- **Backend**: ASP.NET Core 10, MongoDB, Google OAuth + JWT/refresh-token auth, SignalR.
- **Frontend**: Kotlin, Jetpack Compose, Hilt DI, Retrofit/OkHttp, Navigation Compose. Native Android — replaced the original Flutter client (removed 2026-08-25).

```
Native Android Client (Kotlin, Jetpack Compose)
        │  HTTPS/REST (auth, social, chat HTTP)
        │  WebSocket/SignalR (/hubs/chat — real-time message push)
        ▼
ASP.NET Core API (JWT Bearer + SignalR)
        │
        ▼
MongoDB (upsert-first, deterministic MD5 IDs)
```

Backend is four-project layered: `TrackMate.Api` (controllers, hubs, DI/middleware wiring) → `TrackMate.Application` (interfaces only) → `TrackMate.Infrastructure` (Mongo, OAuth, service implementations) → `TrackMate.Domain` (models, DTOs, helpers, no dependency on the others).

Client (`Client/android-native/app/src/main/java/com/trackmate/app/`) is layered by concern, not feature: `core/` (network, storage, util), `data/` (`remote/` Retrofit APIs + DTOs, `repository/`, `realtime/` SignalR client), `domain/model/` (plain data classes), `ui/<feature>/` (Compose screens + `@HiltViewModel`s colocated), `ui/theme/` + `ui/components/` (design system, see [UI Design System](#ui-design-system)), `service/` (Android foreground/FCM services). Started as a near-1:1 port of the old Flutter file-by-file structure — many non-UI Kotlin files still carry a doc-comment naming the Dart file they replaced; the `ui/` layer was restructured during the 2026-10-02 design-system pass (larger screens split into sibling files per package) and mostly no longer does.

## Feature Map

| Feature | User Journey |
|---------|-------------|
| Startup | Native splash → Compose UI init → Hilt DI wiring |
| Location Permission | Blocking again, app-lifetime: splash gates on it (after the update/auth check, before home/login), and `LocationResolutionViewModel`/`LocationResolutionPrompt` re-trigger Android's native "Turn on device location?" resolution dialog any time the OS location toggle is switched off during the session (see `LocationAvailabilityMonitor` under Shared Infrastructure). Gate hard-requires `ACCESS_BACKGROUND_LOCATION` (API 29+), not just foreground fine/coarse — the background foreground service must keep uploading while the app is minimized/closed; Android only shows the inline "Allow all the time" upgrade dialog once, so a foreground-only grant routes to app Settings instead of re-prompting. Supersedes the prior "never blocks app entry" non-blocking design. |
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
`ChatHub` joins each connection to a single group named after its own `UserId` (a personal channel, not a per-conversation group — avoids a gap where conversations created after connecting were invisible to that socket); `ChatController.SendMessage`/`SocialController` resolve a message's recipient `UserId`s and broadcast `NewMessage` to `Clients.Groups(recipientIds)` after each save. The native client receives events via `ChatHubClient` (`data/realtime/`) and appends to its message state without re-fetching; reconnects re-read the access token live from storage rather than a value frozen at connect time. Since WebSocket handshakes can't carry custom headers, the JWT travels as `?access_token=` on the hub URL. Reconnect backs off indefinitely (5s→10s→20s→40s→60s, holding at 60s) instead of giving up after a fixed attempt count, and is also force-triggered on app-foreground-resume and connectivity-regain.

### Centralised Background Location Upload
Location uploads run via an Android foreground service, not a plain in-process timer — `LocationForegroundService` (`service/`) is started/stopped by `LocationLifecycleManager` (`data/realtime/`), an app-wide singleton started once from `TrackMateApp.onCreate()` rather than from any single screen. This keeps location pushing while the app is minimized or fully closed, not just foregrounded — the same requirement the Flutter version's `flutter_foreground_task`-based service met. Requires `ACCESS_BACKGROUND_LOCATION` + `FOREGROUND_SERVICE`/`FOREGROUND_SERVICE_LOCATION` manifest permissions. Full behavioral detail (exact upload cadence, permission-prompt sequencing) hasn't been re-verified against the native implementation yet — see [DECISIONS.md](DECISIONS.md) for the original Flutter-era decision record this was ported from.

### UI Design System
Every screen draws from one token layer instead of private per-screen palettes. `ui/theme/` holds `TrackMateColors` (semantic roles — `bg`, `surface`, `primary`, `textSecondary`, `danger`, chat bubble/`chatAccent` and splash colors — in a light and a dark instance, navy `#2C4A8F` brand with a teal→green chat accent), the Manrope type scale (`TrackMateTypography`, one variable font bundled in `res/font/`), shapes (`TrackMateShapes` + `TmShapes`), and spacing/size scales (`TmSpacing`, `TmSize`). `TrackMateTheme` follows the system light/dark setting, provides the tokens through a CompositionLocal read as `TrackMateTheme.colors`, and builds the Material3 `ColorScheme` from the same tokens so stock widgets (dialogs, sheets, progress) match. `ui/components/` is the shared component library (`TmAvatar`, `TmTopBar`, `TmPrimaryButton`, `TmLoading`/`TmError`/`TmEmpty`, `TmModalSheet`, `TmListRow`, `TmConfirmDialog`, `TmSnackbarHost`, …) — screens compose these rather than hand-rolling avatars, buttons, or state views. The activity runs edge-to-edge (`enableEdgeToEdge()`): `TmTopBar` pads for the status bar, bottom content pads for the navigation bar/IME itself; the always-dark Splash forces light system-bar icons while shown. Non-Compose drawing (osmdroid overlays, marker bitmaps) receives token colors converted to ARGB. User-visible text lives in `res/values/strings_<screen>.xml` (shared labels in `strings.xml`). Rules for using it: [CODING_STANDARDS.md](CODING_STANDARDS.md#frontend-clientandroid-native); why: [DECISIONS.md](DECISIONS.md).

## Features

### Startup
First moments of the app lifecycle — native splash, Flutter widget tree bootstrap, ASP.NET Core service pipeline init. No user interaction; goal is to reach home as fast as possible while still guaranteeing location is on before handoff (see Location Permission below).

- **Backend**: `Program.cs` is a thin entry point — delegates entirely to `ServiceExtensions` (see Shared Infrastructure below) then runs the app. Scalar UI replaces Swagger for API docs.
- **Frontend**: `TrackMateApp.onCreate()` (Hilt-injected `Application`) wires up app-wide lifecycle managers (chat hub, push token, location) before any screen renders. `MainActivity` hosts a Compose `NavHost` starting at `SplashScreen`, with `UpdateOverlay` rendered as a permanent sibling `Box` above it (see "Version display" in [WORKFLOWS.md](WORKFLOWS.md)). `SplashViewModel` fetches version+auth info itself, resolves the update gate, then the location gate, before routing to Home or Login — see [WORKFLOWS.md](WORKFLOWS.md) for the exact gate order. Ported from the Flutter `SplashScreen`/`RootApp` design described in [DECISIONS.md](DECISIONS.md) ("Location awareness made non-blocking except on Map", superseded) — same blocking-splash behavior, native implementation.

### Entry (Google Sign-In)
OAuth-only auth, `/api/auth` endpoints. A user with no valid token lands here; account is created automatically on first sign-in. On success, GoRouter redirects to Home.

- **Backend**: `AuthController` exposes `POST /signin/oauth` and `POST /refresh`. `AuthService.SignInWithOAuthAsync` resolves the provider via `IOAuthProviderFactory` → `IOAuthProvider.VerifyTokenAsync` (only `GoogleOAuthProvider` implemented, verifies via Google's `tokeninfo` endpoint) → looks up `AuthModel` by a deterministic `authId` (MD5 of `"{authType}/{sub}"`) → creates or updates the account → `TokenService` issues an access token (JWT HS256, 1h expiry) + a cryptographically random refresh token. `POST /refresh` validates + revokes the old `RefreshTokenModel` and issues a new pair — refresh tokens are one-time-use, each refresh rotates the token. Adding a new OAuth provider only requires implementing `IOAuthProvider` and registering it in `ServiceExtensions` — the factory picks it up automatically.
- **Frontend**: `LoginScreen` is the sole auth entry point — a single "Continue with Google" button. `LoginViewModel.signIn()` → `AuthRepository` → `GoogleSignInHelper` (native Google sign-in) → `AuthApi` posts to `/signin/oauth` → tokens persisted via `TokenStore` (`core/storage/`). A 401 anywhere in the app is handled by `TokenAuthenticator` (`core/network/`, an OkHttp `Authenticator`) — calls `/refresh`, stores new tokens, retries the original request — the native equivalent of the old shared Dio refresh interceptor.

### Home
Main hub after login: conversation list, friend management, group creation/management, profile/logout. `HomeScreen.initState` is the **bootstrap point for all real-time and background services** — starts `LocationUploadService` and connects the SignalR hub, both active for the lifetime of the home session.

- **Backend**: `SocialController` (`/api/social`) — friend search/requests, DM creation, group CRUD, member role management, proximity-based nearby-user discovery. Conversation IDs are deterministic MD5 of sorted participant IDs (O(1) DM lookup, no secondary index); group IDs are MD5 of `"group:{creatorId}:{timestamp}"`. Member locations live inside `GroupModel.Members[].Location`, updated via `PUT /api/social/groups/{id}/location`.
- **Frontend**: `HomeScreen`/`HomeViewModel` (conversation list, pull-to-refresh), `AddConversationScreen`/`AddConversationViewModel` (search + start DM/group), `GroupManageScreen`/`GroupManageViewModel` (members/roles), all via `SocialApi` → `SocialRepository`. Home's `ModalNavigationDrawer` (hamburger icon in the top bar's trailing actions) holds New Conversation / Profile / Logout — replaced the old `⋮` overflow menu, which only ever held Logout. The drawer slides in from the end (right) edge: M3 only anchors it to the start edge, so `HomeScreen` flips `LocalLayoutDirection` around it and restores the real direction for the drawer body and the screen. `ProfileScreen`/`ProfileViewModel` show the signed-in user's avatar and display name (the raw userId is no longer shown — `AuthUser` has no friendlier field such as email) with a logout button. Logout from either Profile or the drawer goes through a shared confirmation dialog (`TmLogoutDialog`). Home tiles show relative timestamps (`formatRelativeTime`: today's time / "Yesterday" / weekday / date) and per-tab empty states; group creation is blocked until a name is entered.

### Conversation (Chat)
Real-time direct + group chat, delivered via SignalR WebSocket push (HTTP polling removed). `ConversationScreen` is a tab container: **Chat tab** (live messages) + **Map tab** (see Live Map below).

- **Backend**: `ChatController` (`/api/chat`) — `GET /messages` (cursor-paginated: `beforeOrder`/`limit` query params, returns `MessagesPageDto{Messages (ascending), HasMore, NextCursor}`, fetched newest-first internally then reversed for display), `POST /messages` (send + SignalR broadcast + FCM push), `PUT /read`. `ChatHub` (SignalR, `/hubs/chat`) groups each connection by `UserId` (personal channel, not per-conversation — see the SignalR pattern under Shared Infrastructure). Message IDs are deterministic MD5 of `"{conversationId}:{order}"` (prevents duplicate inserts on retry); unread count = `totalMessages - userLastReadOrder`. After the SignalR broadcast, `SendMessage` also sends an FCM push to other members via `IPushNotificationService`, wrapped in its own try/catch — push is best-effort and must never break message sending. Delivered/seen state is durable: `ChatHub.AckDelivered` persists onto `MessageModel.DeliveredTo` instead of a pure fire-and-forget relay, so a dropped connection no longer leaves a sender's tick stuck at "sent" forever. Live-pushed `NewMessage` payloads now include reply fields (`ReplyToId`, etc.), not just on the initial page fetch. `GET /messages` requires authentication and a conversation-membership check (previously open — conversation IDs are deterministic MD5s, guessable from just two user IDs); the same response now also surfaces the DM peer's read watermark and registers a REST-fetching recipient as delivered, not just a live-push one. `MessageCnt`/`DeliveredTo` writes go through atomic `IncrementAsync`/`AddToSetAsync` primitives on `IDatabaseContext` instead of a read-modify-write `ReplaceOneAsync`, closing a race where concurrent sends/acks could silently clobber each other (see [CODING_STANDARDS.md](CODING_STANDARDS.md#backend-api)). Sends carry a client-generated `ClientMessageId` end-to-end so a retried send is recognized server-side instead of duplicating.
- **Frontend**: `ConversationViewModel` loads the first page on open and exposes pagination via cursor for older pages; live SignalR messages are appended without re-fetching. Messages queued while offline go through `ChatOutboxRepository`, a disk-persisted send queue that survives an app kill and retries when the hub reconnects (`ChatHubLifecycleManager`). `ChatTab` subscribes to live message events filtered by conversation. Push notifications (`TrackMateFcmService`) show a local notification unless the target conversation is the one on-screen (`ActiveConversationTracker`); tapping one clears the tray and opens Home (see `MainActivity.consumeOpenHomeExtra()`), not the specific conversation — same behavior as the Flutter version, for the same reason (a direct deep-link into the conversation screen from just an ID broke title/avatar/back-navigation). `ConversationViewModel`/`ConversationListCache` also resync (re-fetch the newest page) on `ChatHubClient.reconnected` rather than relying purely on live events — a dropped connection previously lost any missed broadcast until the screen was torn down and rebuilt. Outbox sends reuse the same `clientMessageId` across retries so the HTTP response and the live `NewMessage` echo both resolve against the same placeholder bubble instead of duplicating; permanent (4xx) failures surface a terminal FAILED status with tap-to-retry instead of retrying forever indistinguishably from "still trying". The chat UI is split across `ChatTab` (screen + list), `MessageRow` (bubbles, ticks, avatars, dividers), `SwipeToReplyRow`, `ChatInputBar` and `EmojiPicker`. Avatars use the sender's `senderName` (own avatar: the signed-in user's display name, from `ConversationViewModel.user`); tapping a bubble reveals its time and ticks, long-press offers Copy.

### Live Map
Live location sharing inside a group conversation — the second tab in `ConversationScreen`. Polls member positions every 30 s; offers in-app OSRM-based navigation (route + ETA drawn on the map, no Google Maps handoff). Own-position upload is handled globally by `LocationUploadService`, not by this tab.

- **Backend**: `UserLocation` (one document per user, `Id = userId` — upsert by primary key, zero index overhead) plus `LocationDto` embedded in `GroupMemberDto` so the client gets positions in the same group fetch. The upsert endpoint lives on `SocialController` (`PUT /api/social/groups/{id}/location`), since location updates are part of the group lifecycle.
- **Frontend**: `MapTab`/`MapViewModel` — `osmdroid` view (not Google Maps, and not the Flutter version's `flutter_map`), polls `SocialApi` and updates pins via `MapMarkerRenderer`. Tapping "Navigate" fetches a driving route from the public OSRM demo server (`router.project-osrm.org`, no API key, via the dedicated `OsrmClient`/`OsrmApi`) and draws it as a polyline with a distance/ETA banner.
  - **Overlay updates**: `MapOverlayController` (`MapOverlays.kt`) owns the osmdroid overlays. It rebuilds only when the member/route data changes and caches marker icons per member state. The pulsing "me" dot (`MeMarkerOverlay`) reads the animation value only at draw time, and a `snapshotFlow` just calls `invalidate()`, so animation frames redraw without rebuilding overlays or bitmaps.
  - **Lifecycle**: the `MapView` is driven through `onResume`/`onPause` by a lifecycle observer, and `onDetach` runs in the AndroidView's `onRelease` (osmdroid's own detach-on-window-detach is off). Our overlays are pulled off first so `Marker.onDetach` can't recycle cached icons.
  - **States**: `MapUiState` carries `isLoading`/`error`. A spinner shows until the first fetch, an error banner offers Retry, and the "no locations" card appears only after loading.
  - **Camera**: re-center and fit-everyone controls, and the camera fits all members after the first successful fetch.
  - **Dark mode**: tiles are color-inverted.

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

### Frontend (`Client/android-native/app/src/main/java/com/trackmate/app/`)

| Component | Purpose |
|---|---|
| `TrackMateApp` | `@HiltAndroidApp` `Application` — starts app-wide lifecycle managers before any screen renders |
| `MainActivity` | Single Activity; hosts the Compose `NavHost` + `UpdateOverlay`/`GlobalErrorSnackbarHost`/`LocationResolutionPrompt` siblings |
| `NetworkModule` | Hilt module — four qualified OkHttp/Retrofit clients: `@MainClient` (authenticated), `@RefreshClient` (sign-in/refresh/app endpoints, no auth), `@WebSocketClient` (raw SignalR socket), `@OsrmClient` (public routing server) |
| `AuthInterceptor` / `TokenAuthenticator` | Add the Bearer header / handle 401 → refresh → retry (OkHttp `Authenticator`) |
| `GlobalErrorInterceptor` / `GlobalErrorBus` / `GlobalErrorSnackbarHost` | Non-silent API errors surfaced as a global snackbar; opt out per-call with `SilentError` |
| `TokenStore` | Encrypted token persistence (`androidx.security` + DataStore) |
| `ChatHubClient` / `ChatHubLifecycleManager` | Raw WebSocket SignalR client + app-wide connect/disconnect lifecycle |
| `LocationForegroundService` / `LocationLifecycleManager` | Background GPS upload foreground service + its app-wide start/stop lifecycle |
| `LocationAvailabilityMonitor` / `LocationResolutionViewModel`+`LocationResolutionPrompt` | Tracks OS location toggle + permission state; re-triggers the native "turn on location" resolution dialog any time the toggle is switched off mid-session |
| `PushTokenLifecycleManager` | Registers/unregisters the FCM device token as sign-in state changes |
| `ChatOutboxRepository` | Disk-persisted offline send queue, retries on hub reconnect |
| `AppRepository` / `AppUpdateRepository` / `AppUpdateDownloadRepository` | Cold-start auth check, version-compare, in-app APK download+install |
| `GeoUtils` | Straight-line (haversine) distance + formatting |
| `ui/theme/` (`TrackMateTheme`, `TrackMateColors`, `TrackMateTypography`, `TmShapes`, `TmSpacing`/`TmSize`) | Design tokens, light + dark, Manrope type scale — see [UI Design System](#ui-design-system) |
| `ui/components/` | Shared Compose component library (avatar, top bar, buttons, state views, fields, sheets, rows, dialogs, snackbar) + `formatRelativeTime` |

Full per-file coverage doesn't exist yet at the same depth as the backend table above — the package layout under "Architecture" (top of this doc) is the reliable map of what lives where.

**Native equivalents.** Networking uses the Hilt-provided Retrofit/OkHttp clients above instead of a shared `Dio` instance; state management is per-screen `@HiltViewModel`s exposing `StateFlow` instead of Riverpod providers; navigation is Navigation Compose's `NavHost` (`MainActivity.kt`) instead of GoRouter, with routes as string constants in a private `Routes` object rather than a centralized router config. Detailed wiring diagrams for these (matching the depth the old Flutter docs had) haven't been re-created yet — see [CODING_STANDARDS.md](CODING_STANDARDS.md) for the conventions that replace them.

---

`KnowledgeGraph/` (the old per-feature doc vault) was fully migrated into this flat `docs/` set and removed — see the "Knowledge Graph reorganized" entry (superseded) in [DECISIONS.md](DECISIONS.md).
