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
| Live Map | Member locations; 30 s poll (MapTab) / 30 s push (LocationForegroundService) |
| Nearby People | "Nearby" sheet in Add Conversation — up to 10 users within 50 km with a location fresher than 15 min |
| Push Notifications | FCM device token registered per account; best-effort push on every new message |

## Key Cross-Cutting Patterns

### Deterministic IDs
`ChecksumExtension.ToMd5()` (`Api/TrackMate.Domain/Extesnsions/ChecksumExtension.cs` — folder name is misspelled in the actual repo, leave it as-is) turns a deterministic composite key into a short hex ID (MD5 checksum) instead of using `ObjectId`/GUID — eliminates the need for secondary unique indexes on business keys. A model overrides `RepositoryItem.GetId()` to return that composite key, e.g. `UserConversation.GetId()` → `$"{UserId}/{ConversationId}".ChecksumId()`. See the decision record in [DECISIONS.md](DECISIONS.md).

### Upsert-First Persistence
All MongoDB writes use `ReplaceOneAsync(filter, item, new ReplaceOptions{IsUpsert=true})` — no separate insert/update distinction. `MongoDbContext.SaveItemAsync` always does `item.Id = item.GetItemId()` then that same `ReplaceOneAsync` call, for both insert and update.

### Ambient Request Context (`TellMe`)
Caller identity (`UserId`, `Username`) is exposed via a static `AsyncLocal<RequestContext>` accessor (`TellMe`, `Api/TrackMate.Domain/Context/TellMe.cs`), populated by `RequestContextMiddleware` (`Api/TrackMate.Api/Middleware/RequestContextMiddleware.cs`) right after authentication — avoids threading the current-user ID through every service/repository method signature. Middleware order matters (`ServiceExtensions.UseApplicationServices`): `UseForwardedHeaders` (trust nginx's `X-Forwarded-Proto`) → `UseCors` → `UseRateLimiter` → `UseAuthentication` → `UseMiddleware<RequestContextMiddleware>` → `UseAuthorization` → `MapControllers` → `MapHub<ChatHub>("/hubs/chat")`. There is no `UseHttpsRedirection` — TLS terminates at nginx. Because `TellMe` is populated for any request carrying a valid JWT, a few actions skip `[Authorize]` and instead return `401` themselves when `TellMe.UserId` is empty (e.g. `GET /api/social/conversations`); prefer `[Authorize]` on new endpoints.

### OAuth-Only Auth, Pluggable Providers
Google Sign-In only, no password auth. `IOAuthProviderFactory` maps a provider name to an `IOAuthProvider` — adding a provider means registering another implementation, not touching `AuthService`. Refresh tokens are opaque, DB-stored, and rotated one-time-use; both `signin/oauth` and `refresh` sit behind a 5/min-per-IP rate limit.

### Real-Time Messaging via SignalR
`ChatHub` joins each connection to a single group named after its own `UserId` (a personal channel, not a per-conversation group — avoids a gap where conversations created after connecting were invisible to that socket); `ChatController.SendMessage`/`SocialController` resolve a message's recipient `UserId`s and broadcast `NewMessage` to `Clients.Groups(recipientIds)` after each save. The native client receives events via `ChatHubClient` (`data/realtime/`) and appends to its message state without re-fetching; reconnects re-read the access token live from storage rather than a value frozen at connect time. Since WebSocket handshakes can't carry custom headers, the JWT travels as `?access_token=` on the hub URL. Reconnect backs off indefinitely (5s→10s→20s→40s→60s, holding at 60s) instead of giving up after a fixed attempt count, and is also force-triggered on app-foreground-resume and connectivity-regain. Full event contract: [SignalR events](#signalr-events).

### Centralised Background Location Upload
Location uploads run via an Android foreground service, not a plain in-process timer — `LocationForegroundService` (`service/`) is started/stopped by `LocationLifecycleManager` (`data/realtime/`), an app-wide singleton started once from `TrackMateApp.onCreate()` rather than from any single screen. This keeps location pushing while the app is minimized or fully closed, not just foregrounded — the same requirement the Flutter version's `flutter_foreground_task`-based service met. Requires `ACCESS_BACKGROUND_LOCATION` + `FOREGROUND_SERVICE`/`FOREGROUND_SERVICE_LOCATION` manifest permissions. The service uploads on a fixed 30 s tick (`delay(30_000)` in `LocationForegroundService`, matching the Flutter version's `repeat(30000)`) via `PUT /api/social/location`, which upserts the caller's single `UserLocation` document. Permission-prompt sequencing is owned by the splash location gate (see Location Permission in the Feature Map), not by the service.

### UI Design System
Every screen draws from one token layer instead of private per-screen palettes. `ui/theme/` holds `TrackMateColors` (semantic roles — `bg`, `surface`, `primary`, `textSecondary`, `danger`, chat bubble/`chatAccent` and splash colors — in a light and a dark instance, navy `#2C4A8F` brand with a teal→green chat accent), the Manrope type scale (`TrackMateTypography`, one variable font bundled in `res/font/`), shapes (`TrackMateShapes` + `TmShapes`), and spacing/size scales (`TmSpacing`, `TmSize`). `TrackMateTheme` follows the system light/dark setting, provides the tokens through a CompositionLocal read as `TrackMateTheme.colors`, and builds the Material3 `ColorScheme` from the same tokens so stock widgets (dialogs, sheets, progress) match. `ui/components/` is the shared component library (`TmAvatar`, `TmTopBar`, `TmPrimaryButton`, `TmLoading`/`TmError`/`TmEmpty`, `TmModalSheet`, `TmListRow`, `TmConfirmDialog`, `TmSnackbarHost`, …) — screens compose these rather than hand-rolling avatars, buttons, or state views. The activity runs edge-to-edge (`enableEdgeToEdge()`): `TmTopBar` pads for the status bar, bottom content pads for the navigation bar/IME itself; the always-dark Splash forces light system-bar icons while shown. Non-Compose drawing (osmdroid overlays, marker bitmaps) receives token colors converted to ARGB. User-visible text lives in `res/values/strings_<screen>.xml` (shared labels in `strings.xml`). Rules for using it: [CODING_STANDARDS.md](CODING_STANDARDS.md#frontend-clientandroid-native); why: [DECISIONS.md](DECISIONS.md).

## Features

### Startup
First moments of the app lifecycle — native splash, Hilt `Application` + Compose `NavHost` bootstrap, ASP.NET Core service pipeline init. No user interaction; goal is to reach home as fast as possible while still guaranteeing location is on before handoff (see Location Permission below).

- **Backend**: `Program.cs` is a thin entry point — delegates entirely to `ServiceExtensions` (see Shared Infrastructure below) then runs the app. Scalar UI replaces Swagger for API docs.
- **Frontend**: `TrackMateApp.onCreate()` (Hilt-injected `Application`) wires up app-wide lifecycle managers (chat hub, push token, location) before any screen renders. `MainActivity` hosts a Compose `NavHost` starting at `SplashScreen`, with `UpdateOverlay` rendered as a permanent sibling `Box` above it (see "Version display" in [WORKFLOWS.md](WORKFLOWS.md)). `SplashViewModel` fetches version+auth info itself, resolves the update gate, then the location gate, before routing to Home or Login — see [WORKFLOWS.md](WORKFLOWS.md) for the exact gate order. Ported from the Flutter `SplashScreen`/`RootApp` design described in [DECISIONS.md](DECISIONS.md) ("Location awareness made non-blocking except on Map", superseded) — same blocking-splash behavior, native implementation.

### Entry (Google Sign-In)
OAuth-only auth, `/api/auth` endpoints. A user with no valid token lands here; account is created automatically on first sign-in. On success, `MainActivity`'s `LoginScreen` callback navigates to Home with `popUpTo(Routes.SPLASH) { inclusive = true }`, so Back doesn't return to Splash/Login.

- **Backend**: `AuthController` exposes `POST /signin/oauth` and `POST /refresh`. `AuthService.SignInWithOAuthAsync` resolves the provider via `IOAuthProviderFactory` → `IOAuthProvider.VerifyTokenAsync` (only `GoogleOAuthProvider` implemented, verifies via Google's `tokeninfo` endpoint) → looks up `AuthModel` by a deterministic `authId` (MD5 of `"{authType}/{sub}"`) → creates or updates the account → `TokenService` issues an access token (JWT HS256, 1h expiry) + a cryptographically random refresh token. `POST /refresh` validates + revokes the old `RefreshTokenModel` and issues a new pair — refresh tokens are one-time-use, each refresh rotates the token. Adding a new OAuth provider only requires implementing `IOAuthProvider` and registering it in `ServiceExtensions` — the factory picks it up automatically.
- **Frontend**: `LoginScreen` is the sole auth entry point — a single "Continue with Google" button. `LoginViewModel.signIn()` → `AuthRepository` → `GoogleSignInHelper` (native Google sign-in) → `AuthApi` posts to `/signin/oauth` → tokens persisted via `TokenStore` (`core/storage/`). A 401 anywhere in the app is handled by `TokenAuthenticator` (`core/network/`, an OkHttp `Authenticator`) — calls `/refresh`, stores new tokens, retries the original request — the native equivalent of the old shared Dio refresh interceptor.

### Home
Main hub after login: conversation list, friend management, group creation/management, profile/logout. Home does **not** start any background services — the SignalR hub (`ChatHubLifecycleManager`), location upload (`LocationLifecycleManager`) and FCM token registration (`PushTokenLifecycleManager`) are app-wide singletons started from `TrackMateApp.onCreate()` and driven by sign-in state, so they run regardless of which screen is showing.

- **Backend**: `SocialController` (`/api/social`) — own profile (`GET /me`), user search, DM creation, group CRUD, member role management, proximity-based nearby-user discovery (full list: [API endpoints](#api-endpoints)). Conversation IDs are deterministic MD5 of sorted participant IDs (O(1) DM lookup, no secondary index); group IDs are MD5 of `"group:{creatorId}:{timestamp}"`. Member locations are **not** stored on the group: each user has one `UserLocation` document (updated via `PUT /api/social/location`), joined into `GroupMemberDto.Location` at read time. Nearby discovery (`GET /users/nearby`) first fetches, server-side, fresh (< 15 min) locations inside the lat/lon bounding box of a 50 km circle around the caller (`FindFreshLocationsInBoxAsync`; the longitude bound is dropped near the poles or across the antimeridian). It then ranks those by exact haversine distance and keeps at most 10 within 50 km.
- **Frontend**: `HomeScreen`/`HomeViewModel` (conversation list, pull-to-refresh), `AddConversationScreen`/`AddConversationViewModel` (search + start DM/group), `GroupManageScreen`/`GroupManageViewModel` (members/roles), all via `SocialApi` → `SocialRepository`. Home's `ModalNavigationDrawer` (hamburger icon in the top bar's trailing actions) holds New Conversation / Profile / Logout — replaced the old `⋮` overflow menu, which only ever held Logout. The drawer slides in from the end (right) edge: M3 only anchors it to the start edge, so `HomeScreen` flips `LocalLayoutDirection` around it and restores the real direction for the drawer body and the screen. `ProfileScreen`/`ProfileViewModel` show the signed-in user's avatar and display name (the raw userId is no longer shown — `AuthUser` has no friendlier field such as email) with a logout button. Logout from either Profile or the drawer goes through a shared confirmation dialog (`TmLogoutDialog`). Home tiles show relative timestamps (`formatRelativeTime`: today's time / "Yesterday" / weekday / date) and per-tab empty states; group creation is blocked until a name is entered.

### Conversation (Chat)
Real-time direct + group chat, delivered via SignalR WebSocket push (HTTP polling removed). `ConversationScreen` is a tab container: **Chat tab** (live messages) + **Map tab** (see Live Map below).

- **Backend**: `ChatController` (`/api/chat`) — `GET /messages` (cursor-paginated: `beforeOrder`/`limit` query params, returns `MessagesPageDto{Messages (ascending), HasMore, NextCursor}`, fetched newest-first internally then reversed for display), `POST /messages` (send + SignalR broadcast + FCM push), `PUT /read`. `ChatHub` (SignalR, `/hubs/chat`) groups each connection by `UserId` (personal channel, not per-conversation — see the SignalR pattern under Shared Infrastructure). Message IDs are deterministic MD5 of `"{conversationId}/{order}"` (prevents duplicate inserts on retry); unread count = `totalMessages - userLastReadOrder`. After the SignalR broadcast, `SendMessage` also sends an FCM push to other members via `IPushNotificationService`, wrapped in its own try/catch — push is best-effort and must never break message sending. Delivered/seen state is durable: `ChatHub.AckDelivered` persists onto `MessageModel.DeliveredTo` instead of a pure fire-and-forget relay, so a dropped connection no longer leaves a sender's tick stuck at "sent" forever. Live-pushed `NewMessage` payloads now include reply fields (`ReplyToId`, etc.), not just on the initial page fetch. `GET /messages` requires authentication and a conversation-membership check (previously open — conversation IDs are deterministic MD5s, guessable from just two user IDs); the same response now also surfaces the DM peer's read watermark and registers a REST-fetching recipient as delivered, not just a live-push one. `MessageCnt`/`DeliveredTo` writes go through atomic `IncrementAsync`/`AddToSetAsync` primitives on `IDatabaseContext` instead of a read-modify-write `ReplaceOneAsync`, closing a race where concurrent sends/acks could silently clobber each other (see [CODING_STANDARDS.md](CODING_STANDARDS.md#backend-api)). Sends carry a client-generated `ClientMessageId` end-to-end so a retried send is recognized server-side instead of duplicating.
- **Frontend**: `ConversationViewModel` loads the first page on open and exposes pagination via cursor for older pages; live SignalR messages are appended without re-fetching. Messages queued while offline go through `ChatOutboxRepository`, a disk-persisted send queue that survives an app kill and retries when the hub reconnects (`ChatHubLifecycleManager`). `ChatTab` subscribes to live message events filtered by conversation. Push notifications (`TrackMateFcmService`) show a local notification unless the target conversation is the one on-screen (`ActiveConversationTracker`); tapping one clears the tray and opens Home (see `MainActivity.consumeOpenHomeExtra()`), not the specific conversation — same behavior as the Flutter version, for the same reason (a direct deep-link into the conversation screen from just an ID broke title/avatar/back-navigation). `ConversationViewModel`/`ConversationListCache` also resync (re-fetch the newest page) on `ChatHubClient.reconnected` rather than relying purely on live events — a dropped connection previously lost any missed broadcast until the screen was torn down and rebuilt. Outbox sends reuse the same `clientMessageId` across retries so the HTTP response and the live `NewMessage` echo both resolve against the same placeholder bubble instead of duplicating; permanent (4xx) failures surface a terminal FAILED status with tap-to-retry instead of retrying forever indistinguishably from "still trying". The chat UI is split across `ChatTab` (screen + list), `MessageRow` (bubbles, ticks, avatars, dividers), `SwipeToReplyRow`, `ChatInputBar` and `EmojiPicker`. Avatars use the sender's `senderName` (own avatar: the signed-in user's display name, from `ConversationViewModel.user`); tapping a bubble reveals its time and ticks, long-press offers Copy.

### Live Map
Live location sharing inside a conversation — the second tab in `ConversationScreen`, for both groups and DMs. Polls member positions every 30 s (`MapViewModel.POLL_INTERVAL_MS`); offers in-app OSRM-based navigation (route + ETA drawn on the map, no Google Maps handoff). Own-position upload is handled globally by `LocationForegroundService`, not by this tab.

- **Backend**: `UserLocation` (one document per user, `Id = userId` — upsert by primary key, zero index overhead) plus `LocationDto` embedded in `GroupMemberDto` so the client gets positions in the same group fetch (`GET /api/social/groups/{id}`). DMs use `GET /api/social/conversations/{conversationId}/location`, which returns the caller and the peer shaped as a 2-entry `GroupMemberDto` list so the client reuses the group-map rendering. Writes go through `PUT /api/social/location` (user-scoped, not group-scoped).
- **Frontend**: `MapTab`/`MapViewModel` — `osmdroid` view (not Google Maps, and not the Flutter version's `flutter_map`), polls `SocialApi` and updates pins via `MapMarkerRenderer`. Tapping "Navigate" fetches a driving route from the public OSRM demo server (`router.project-osrm.org`, no API key, via the dedicated `OsrmClient`/`OsrmApi`) and draws it as a polyline with a distance/ETA banner.
  - **Overlay updates**: `MapOverlayController` (`MapOverlays.kt`) owns the osmdroid overlays. It rebuilds only when the member/route data changes and caches marker icons per member state. The pulsing "me" dot (`MeMarkerOverlay`) reads the animation value only at draw time, and a `snapshotFlow` just calls `invalidate()`, so animation frames redraw without rebuilding overlays or bitmaps.
  - **Lifecycle**: the `MapView` is driven through `onResume`/`onPause` by a lifecycle observer, and `onDetach` runs in the AndroidView's `onRelease` (osmdroid's own detach-on-window-detach is off). Our overlays are pulled off first so `Marker.onDetach` can't recycle cached icons.
  - **States**: `MapUiState` carries `isLoading`/`error`. A spinner shows until the first fetch, an error banner offers Retry, and the "no locations" card appears only after loading.
  - **Camera**: re-center and fit-everyone controls, and the camera fits all members after the first successful fetch.
  - **Dark mode**: tiles are color-inverted.

### Push Notifications
- **Backend**: `DeviceTokenController` (`/api/device-token`, `[Authorize]`) — `POST` registers and `DELETE` unregisters an FCM token (body `DeviceTokenRequest{Token}`), both `204`. Tokens are stored on `AccountModel.DeviceTokens` by `PushNotificationService` through atomic `AddToSetAsync`/`PullAsync` (`$addToSet`/`$pull`), so concurrent registrations can't overwrite each other. The same service which also sends the FCM message after `ChatController.SendMessage` (best-effort, own try/catch, `ILogger` on failure).
- **Frontend**: `PushTokenLifecycleManager` (`data/realtime/`) watches `AuthStateHolder.user`, registering the current FCM token on sign-in and unregistering it on logout; `TrackMateFcmService.onNewToken` re-registers a rotated token while signed in. `TrackMateFcmService.onMessageReceived` receives messages and shows a local notification unless `ActiveConversationTracker` says that conversation is on-screen.

## API Endpoints

All routes are under the API base URL; `[A]` = requires a valid JWT. Request/response DTOs live in `Api/TrackMate.Domain/DTOs/`.

| Controller | Method + route | Purpose |
|---|---|---|
| `AuthController` | `POST /api/auth/signin/oauth` | Verify Google ID token, create/update account, issue access + refresh token (5/min/IP) |
| | `POST /api/auth/refresh` | Rotate refresh token, issue new pair (5/min/IP) |
| `AppController` | `GET /api/app/version` | Backend version (no auth) |
| | `POST /api/app/authenticate` | Cold-start version + auth decision, refreshes tokens if needed |
| `SocialController` | `GET /api/social/me` [A] | Caller's own name + photo |
| | `GET /api/social/users/search?q=` [A] | Case-insensitive substring match on display name or auth identifier |
| | `GET /api/social/users/nearby` [A] | Up to 10 users within 50 km, location < 15 min old |
| | `GET /api/social/conversations` [A]* | Caller's conversation list, newest first, with unread counts |
| | `POST /api/social/conversations/dm` [A] | Get-or-create the DM with a user (deterministic ID) |
| | `GET /api/social/conversations/{id}/location` [A] | Caller + DM peer locations |
| | `PUT /api/social/location` [A] | Upsert caller's `UserLocation` |
| | `GET /api/social/groups` / `GET /api/social/groups/{id}` [A] | Caller's groups / one group, with member locations |
| | `POST /api/social/groups` [A] | Create group; caller becomes Admin; posts a system message |
| | `GET /api/social/groups/{id}/members` [A] | Member list |
| | `POST /api/social/groups/{id}/members` [A] | Bulk-add members (skips duplicates); posts a system message |
| | `PUT /api/social/groups/{id}/members/{userId}` [A] | Change a member's role (Admin only) |
| | `DELETE /api/social/groups/{id}/members/{userId}` [A] | Remove a member (Admin only) |
| `ChatController` | `GET /api/chat/{conversationId}/messages?beforeOrder=&limit=` [A] | Cursor-paginated history; membership-checked |
| | `POST /api/chat/{conversationId}/messages` [A] | Send (idempotent on `ClientMessageId`), broadcast `NewMessage`, FCM push |
| | `PUT /api/chat/{conversationId}/read` [A] | Advance read watermark, broadcast `MessagesRead` |
| `DeviceTokenController` | `POST` / `DELETE /api/device-token` [A] | Register / unregister FCM token |

\* No `[Authorize]` attribute (commented out); the action returns `401` itself when `TellMe.UserId` is empty.

## SignalR Events

Hub: `ChatHub` at `/hubs/chat`, JWT via `?access_token=`. Every connection joins a group named after its own `UserId`; servers broadcast to `Clients.Groups(memberIds)`.

| Direction | Name | Sent by | Payload |
|---|---|---|---|
| server → client | `NewMessage` | `ChatController.SendMessage`, `SocialController` (group-created / members-added system messages) | `MessageDto` (incl. reply fields, `ClientMessageId`) |
| server → client | `MessagesRead` | `ChatController` `PUT /read` | `{ conversationId, userId, lastReadMessageOrder }` |
| server → client | `MessageDelivered` | `ChatHub.AckDelivered` (to the sender's group only) | `{ conversationId, messageId }` |
| client → server | `AckDelivered` | `ChatHubClient` on receiving a `NewMessage` | persists recipient onto `MessageModel.DeliveredTo` via `AddToSetAsync` |

## Data Model

One Mongo collection per document class, named `typeof(T).Name.ToLower()`. All derive from `RepositoryItem` and are written through `SaveItemAsync` (upsert on `GetId()`).

| Document | `Id` | Key fields |
|---|---|---|
| `AccountModel` | user ID | `FullName`, `Nickname`, `PhotoUrl`, `CreatedAt`, `DeviceTokens` (atomic `$addToSet`/`$pull`) |
| `AuthModel` | MD5 of `"{AuthType}/{Identifier}"` (`AuthHelper.GetAuthId`) | `UserId`, `Type`, `Identifier` (Google `sub`), `DisplayName`, `IsVerified`, `LastUsedAt` |
| `RefreshTokenModel` | the refresh token itself (random, stored unhashed) | `UserId`, `AuthId`, `IsRevoked`, `ExpiresAt` |
| `Conversation` | MD5 of sorted participant IDs (DM) or the group ID | `LastMessagePreview`, `MessageCnt` (atomic `$inc`), `UpdatedAt` |
| `UserConversation` | MD5 of `"{UserId}/{ConversationId}"` | `Title`, `IsGroup`, `GroupId`, `LastReadMessageOrder`, `IsMuted`/`IsPinned`/`IsArchived`/`IsDeleted` |
| `MessageModel` | MD5 of `"{ConversationId}/{Order}"` | `SenderId`, `Type` (`MessageType`), `Order`, `TextContent`, `ReplyToMessageId`/`ReplyToMessageContent`, `ClientMessageId`, `DeliveredTo` (atomic `$addToSet`), `SentAt` |
| `GroupModel` | MD5 of `"group:{creatorId}:{timestamp}"` | `GroupName`, `Members` (`GroupMember{UserId, Role}`), `CreatedBy`, `CreatedAt` |
| `UserLocation` | user ID | `Latitude`, `Longitude`, `Accuracy`, `LastUpdated` |

Enums (`Models/Enums/`): `AuthType`, `GroupMemberRole`, `MessageType`.

### Known gaps (flag, don't imitate)
- **User search still scans.** `GET /users/search` loads every `AccountModel` and `AuthModel` and substring-matches in memory (case-insensitive, on display name or username). Every other read filters server-side through `IDatabaseContext.FindAsync`; search needs a text or regex index to do the same.
- **No secondary indexes.** `FindAsync` filters on non-`_id` fields (`UserConversation.UserId`/`ConversationId`, `AuthModel.UserId`, `UserLocation.LastUpdated`/`Latitude`/`Longitude`, `GroupModel.Members.UserId`) run as server-side collection scans. Only the matching documents cross the wire now, but Mongo still reads every document until indexes exist. Adding indexes would be a deliberate departure from the "deterministic IDs instead of indexes" decision ([DECISIONS.md](DECISIONS.md)).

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
| `PushNotificationService` | FCM sender + device-token storage on `AccountModel.DeviceTokens`; the only `ILogger` user (see [CODING_STANDARDS.md](CODING_STANDARDS.md#backend-api)) |
| Rate limiter | `"login"` policy — fixed window, 5 requests/min per IP, no queue, `429` on reject — applied via `[EnableRateLimiting("login")]` to `signin/oauth` and `refresh` (`ServiceExtensions.AddRateLimiting`) |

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
| `ConversationListCache` | Shared in-memory conversation list; re-fetches on every live `NewMessage`/`MessagesRead` event and on hub reconnect |
| `ActiveConversationTracker` | Which conversation is on-screen, so FCM suppresses its notification |
| `TrackMateFcmService` | `FirebaseMessagingService` — shows local notifications, re-registers rotated tokens |
| `AppRepository` / `AppUpdateRepository` / `AppUpdateDownloadRepository` | Cold-start auth check, version-compare, in-app APK download+install |
| `GeoUtils` | Straight-line (haversine) distance + formatting |
| `ui/theme/` (`TrackMateTheme`, `TrackMateColors`, `TrackMateTypography`, `TmShapes`, `TmSpacing`/`TmSize`) | Design tokens, light + dark, Manrope type scale — see [UI Design System](#ui-design-system) |
| `ui/components/` | Shared Compose component library (avatar, top bar, buttons, state views, fields, sheets, rows, dialogs, snackbar) + `formatRelativeTime` |

This table covers app-wide plumbing only; per-screen classes are listed under each feature above, and the package layout at the top of this doc maps the rest.

**Native equivalents.** Networking uses the Hilt-provided Retrofit/OkHttp clients above instead of a shared `Dio` instance; state management is per-screen `@HiltViewModel`s exposing `StateFlow` instead of Riverpod providers; navigation is Navigation Compose's `NavHost` (`MainActivity.kt`) instead of GoRouter, with routes as string constants in a private `Routes` object rather than a centralized router config. Wiring:

```
TrackMateApp.onCreate()
 ├─ ChatHubLifecycleManager ──► ChatHubClient (@WebSocketClient, ?access_token=) ──► /hubs/chat
 │                                 └─ newMessages / messagesRead / reconnected flows
 │                                      ├─► ConversationListCache (Home list)
 │                                      ├─► ConversationViewModel (open chat)
 │                                      └─► ChatOutboxRepository (flush on reconnect)
 ├─ LocationLifecycleManager ──► LocationForegroundService ──► PUT /api/social/location (30 s)
 └─ PushTokenLifecycleManager ──► DeviceTokenRepository ──► /api/device-token

Screen ─► @HiltViewModel (StateFlow<UiState>) ─► *Repository ─► *Api (Retrofit)
                                                      └─ @MainClient: AuthInterceptor → GlobalErrorInterceptor,
                                                         TokenAuthenticator (401 → @RefreshClient /refresh → retry)
```

Conventions for each layer: [CODING_STANDARDS.md](CODING_STANDARDS.md#frontend-clientandroid-native).

---

`KnowledgeGraph/` (the old per-feature doc vault) was fully migrated into this flat `docs/` set and removed — see the "Knowledge Graph reorganized" entry (superseded) in [DECISIONS.md](DECISIONS.md).
