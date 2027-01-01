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
| Conversation (Chat) | Direct & group messaging; real-time delivery via SignalR; voice messages; edit/delete own messages, reactions, @mentions (groups), Google Chat-style threads |
| Live Map | Member locations; 30 s poll (MapTab) / 30 s push (LocationForegroundService) |
| Nearby People | "Nearby" sheet in Add Conversation — up to 10 users within 50 km with a location fresher than 15 min |
| Push Notifications | FCM device token registered per account; best-effort push on every new message |

## Key Cross-Cutting Patterns

### Deterministic IDs
`ChecksumExtension.ToMd5()` (`Api/TrackMate.Domain/Extesnsions/ChecksumExtension.cs` — folder name is misspelled in the actual repo, leave it as-is) turns a deterministic composite key into a short hex ID (MD5 checksum) instead of using `ObjectId`/GUID — eliminates the need for secondary unique indexes on business keys. A model overrides `RepositoryItem.GetId()` to return that composite key, e.g. `UserConversation.GetId()` → `$"{UserId}/{ConversationId}".ChecksumId()`. See the decision record in [DECISIONS.md](DECISIONS.md).

### Upsert-First Persistence
All MongoDB writes use `ReplaceOneAsync(filter, item, new ReplaceOptions{IsUpsert=true})` — no separate insert/update distinction. `MongoDbContext.SaveItemAsync` always does `item.Id = item.GetItemId()` then that same `ReplaceOneAsync` call, for both insert and update.

### Ambient Request Context (`TellMe`)
Caller identity (`UserId`, `Username`) is exposed via a static `AsyncLocal<RequestContext>` accessor (`TellMe`, `Api/TrackMate.Domain/Context/TellMe.cs`), populated by `RequestContextMiddleware` (`Api/TrackMate.Api/Middleware/RequestContextMiddleware.cs`) right after authentication — avoids threading the current-user ID through every service/repository method signature. Middleware order matters (`ServiceExtensions.UseApplicationServices`): `UseForwardedHeaders` (trust nginx's `X-Forwarded-Proto`) → `UseCors` → `UseAuthentication` → `UseRateLimiter` (after authentication, so per-user policies can partition on the JWT `UserId` claim) → `UseMiddleware<RequestContextMiddleware>` → `UseAuthorization` → `MapControllers` → `MapHub<ChatHub>("/hubs/chat")`. There is no `UseHttpsRedirection` — TLS terminates at nginx. Because `TellMe` is populated for any request carrying a valid JWT, a few actions skip `[Authorize]` and instead return `401` themselves when `TellMe.UserId` is empty (e.g. `GET /api/social/conversations`); prefer `[Authorize]` on new endpoints.

### OAuth-Only Auth, Pluggable Providers
Google Sign-In only, no password auth. `IOAuthProviderFactory` maps a provider name to an `IOAuthProvider` — adding a provider means registering another implementation, not touching `AuthService`. Refresh tokens are opaque and rotated one-time-use; only their SHA-256 hash is stored, so a database leak can't be replayed as sessions. Both `signin/oauth` and `refresh` sit behind a 5/min-per-IP rate limit (`/api/app/authenticate`, which can also rotate tokens, behind 30/min per IP).

### Real-Time Messaging via SignalR
`ChatHub` joins each connection to a single group named after its own `UserId` (a personal channel, not a per-conversation group — avoids a gap where conversations created after connecting were invisible to that socket); `ChatController.SendMessage`/`SocialController` resolve a message's recipient `UserId`s and broadcast `NewMessage` to `Clients.Groups(recipientIds)` after each save. The native client receives events via `ChatHubClient` (`data/realtime/`) and appends to its message state without re-fetching; reconnects re-read the access token live from storage rather than a value frozen at connect time. Since WebSocket handshakes can't carry custom headers, the JWT travels as `?access_token=` on the hub URL. Reconnect backs off indefinitely (5s→10s→20s→40s→60s, holding at 60s) instead of giving up after a fixed attempt count, and is also force-triggered on app-foreground-resume and connectivity-regain. Full event contract: [SignalR events](#signalr-events).

### Centralised Background Location Upload
Location uploads run via an Android foreground service, not a plain in-process timer — `LocationForegroundService` (`service/`) is started/stopped by `LocationLifecycleManager` (`data/realtime/`), an app-wide singleton started once from `TrackMateApp.onCreate()` rather than from any single screen. This keeps location pushing while the app is minimized or fully closed, not just foregrounded — the same requirement the Flutter version's `flutter_foreground_task`-based service met. Requires `ACCESS_BACKGROUND_LOCATION` + `FOREGROUND_SERVICE`/`FOREGROUND_SERVICE_LOCATION` manifest permissions. The service uploads on a fixed 30 s tick (`delay(30_000)` in `LocationForegroundService`, matching the Flutter version's `repeat(30000)`) via `PUT /api/social/location`, which upserts the caller's single (encrypted) `UserLocation` document. The call is `@SilentError` — a failed background upload (offline, 5xx, the per-user `location` rate limit) never shows a snackbar; the next tick simply retries. Permission-prompt sequencing is owned by the splash location gate (see Location Permission in the Feature Map), not by the service.

### Location encrypted at rest
Coordinates are the app's most sensitive data, so `UserLocation` stores latitude/longitude/accuracy only inside `Cipher`: AES-256-GCM (`AesGcmFieldEncryptor`), format `"v1:" + base64(nonce | ciphertext | tag)`, with the owner's userId as associated data so a ciphertext can't be copied onto another user's document. `LastUpdated` stays plaintext so freshness can still be filtered in Mongo. Nothing touches the collection directly — `ILocationStore` (`LocationStore`) is the single path, encrypting on save and returning decrypted `GeoPoint`s; a document that fails to decrypt is logged and treated as "no location" rather than failing the request. The key is `LocationEncryption:Key` (base64, 32 bytes; dev value in `appsettings.Development.json`, prod via env var — see [WORKFLOWS.md](WORKFLOWS.md#backend-release-process-oracle-cloud-vm)). Because coordinates can't be range-queried any more, "nearby" filters on freshness in Mongo and does the distance check in the API after decryption. This protects database dumps, Atlas backups and leaked connection strings, not a compromised API host. Rationale: [DECISIONS.md](DECISIONS.md).

### UI Design System
Every screen draws from one token layer instead of private per-screen palettes. `ui/theme/` holds `TrackMateColors` (semantic roles — `bg`, `surface`, `primary`, `textSecondary`, `danger`, chat bubble/`chatAccent` and splash colors — in a light and a dark instance, navy `#2C4A8F` brand with a teal→green chat accent), the Manrope type scale (`TrackMateTypography`, one variable font bundled in `res/font/`), shapes (`TrackMateShapes` + `TmShapes`), and spacing/size scales (`TmSpacing`, `TmSize`). `TrackMateTheme` follows the system light/dark setting, provides the tokens through a CompositionLocal read as `TrackMateTheme.colors`, and builds the Material3 `ColorScheme` from the same tokens so stock widgets (dialogs, sheets, progress) match. `ui/components/` is the shared component library (`TmAvatar`, `TmTopBar`, `TmPrimaryButton`, `TmLoading`/`TmError`/`TmEmpty`, `TmModalSheet`, `TmListRow`, `TmConfirmDialog`, `TmSnackbarHost`, …) — screens compose these rather than hand-rolling avatars, buttons, or state views. The activity runs edge-to-edge (`enableEdgeToEdge()`): `TmTopBar` pads for the status bar, bottom content pads for the navigation bar/IME itself; the always-dark Splash forces light system-bar icons while shown. Non-Compose drawing (osmdroid overlays, marker bitmaps) receives token colors converted to ARGB. User-visible text lives in `res/values/strings_<screen>.xml` (shared labels in `strings.xml`). Rules for using it: [CODING_STANDARDS.md](CODING_STANDARDS.md#frontend-clientandroid-native); why: [DECISIONS.md](DECISIONS.md).

## Features

### Startup
First moments of the app lifecycle — native splash, Hilt `Application` + Compose `NavHost` bootstrap, ASP.NET Core service pipeline init. No user interaction; goal is to reach home as fast as possible while still guaranteeing location is on before handoff (see Location Permission below).

- **Backend**: `Program.cs` is a thin entry point — delegates entirely to `ServiceExtensions` (see Shared Infrastructure below) then runs the app. Scalar UI replaces Swagger for API docs.
- **Frontend**: `TrackMateApp.onCreate()` (Hilt-injected `Application`) wires up app-wide lifecycle managers (chat hub, push token, location) before any screen renders. `MainActivity` hosts a Compose `NavHost` starting at `SplashScreen`, with `UpdateOverlay` rendered as a permanent sibling `Box` above it (see "Version display" in [WORKFLOWS.md](WORKFLOWS.md)). `SplashViewModel` fetches version+auth info itself, resolves the update gate, then the location gate, before routing to Home or Login — see [WORKFLOWS.md](WORKFLOWS.md) for the exact gate order. Ported from the Flutter `SplashScreen`/`RootApp` design described in [DECISIONS.md](DECISIONS.md) ("Location awareness made non-blocking except on Map", superseded) — same blocking-splash behavior, native implementation.

### Entry (Google Sign-In)
OAuth-only auth, `/api/auth` endpoints. A user with no valid token lands here; account is created automatically on first sign-in. On success, `MainActivity`'s `LoginScreen` callback navigates to Home with `popUpTo(Routes.SPLASH) { inclusive = true }`, so Back doesn't return to Splash/Login.

- **Backend**: `AuthController` exposes `POST /signin/oauth` and `POST /refresh`. `AuthService.SignInWithOAuthAsync` resolves the provider via `IOAuthProviderFactory` → `IOAuthProvider.VerifyTokenAsync` (only `GoogleOAuthProvider` implemented, verifies via Google's `tokeninfo` endpoint) → looks up `AuthModel` by a deterministic `authId` (MD5 of `"{authType}/{sub}"`) → creates or updates the account → `TokenService` issues an access token (JWT HS256, 1h expiry) + a cryptographically random refresh token, persisted as `RefreshTokenModel` keyed by the token's SHA-256 hex (`ChecksumExtension.Sha256Hex`, UTF-8) — the raw token only ever lives on the client. `POST /refresh` looks the presented token up by its hash, then revokes it with a compare-and-set (`IDatabaseContext.SetFieldIfAsync`, condition `!IsRevoked`) before issuing a new pair, so two concurrent refreshes with the same token can't both succeed — refresh tokens are one-time-use, each refresh rotates the token. Tokens issued before hashing (raw token stored as `Id`) are still accepted once via a fallback lookup and rotated into a hashed one, so no session was logged out; that fallback is marked for removal after 2026-12-31, when all such tokens have expired. Adding a new OAuth provider only requires implementing `IOAuthProvider` and registering it in `ServiceExtensions` — the factory picks it up automatically.
- **Frontend**: `LoginScreen` is the sole auth entry point — a single "Continue with Google" button. `LoginViewModel.signIn()` → `AuthRepository` → `GoogleSignInHelper` (native Google sign-in) → `AuthApi` posts to `/signin/oauth` → tokens persisted via `TokenStore` (`core/storage/`). A 401 anywhere in the app is handled by `TokenAuthenticator` (`core/network/`, an OkHttp `Authenticator`) — calls `/refresh`, stores new tokens, retries the original request — the native equivalent of the old shared Dio refresh interceptor.

### Home
Main hub after login: conversation list, friend management, group creation/management, profile/logout. Home does **not** start any background services — the SignalR hub (`ChatHubLifecycleManager`), location upload (`LocationLifecycleManager`) and FCM token registration (`PushTokenLifecycleManager`) are app-wide singletons started from `TrackMateApp.onCreate()` and driven by sign-in state, so they run regardless of which screen is showing.

- **Backend**: `SocialController` (`/api/social`) — own profile (`GET /me`), user search, DM creation, group CRUD, member role management, proximity-based nearby-user discovery (full list: [API endpoints](#api-endpoints)). Conversation IDs are deterministic MD5 of sorted participant IDs (O(1) DM lookup, no secondary index); group IDs are MD5 of `"group:{creatorId}:{timestamp}"`. Member locations are **not** stored on the group: each user has one `UserLocation` document (updated via `PUT /api/social/location`), joined into `GroupMemberDto.Location` at read time. Nearby discovery (`GET /users/nearby`) fetches every fresh (< 15 min) location except the caller's through `ILocationStore.GetFreshAsync` (freshness is the only filter Mongo can apply — coordinates are encrypted), then decrypts, ranks by exact haversine distance and keeps at most 10 within 50 km. Fine at current scale; revisit if the active-user count grows large. Group reads (`GET /groups/{id}`, `/groups/{id}/members`) are members-only (404 otherwise), so member locations never leak to outsiders. Removing a member (`DELETE /groups/{id}/members/{userId}`) also soft-deletes their `UserConversation` for the group (`IsDeleted`/`DeletedAt`) — chat membership is decided by that row, not `GroupModel.Members`, so this is what actually cuts off reading, posting and live events — and posts a "<name> removed." system message, sent to the removed user too so their list drops the group at once. Re-adding overwrites the row, restoring access. `PostGroupSystemMessageAsync` is the shared path for both the "added" and "removed" system messages.
- **Frontend**: `HomeScreen`/`HomeViewModel` (conversation list, pull-to-refresh), `AddConversationScreen`/`AddConversationViewModel` (search + start DM/group), `GroupManageScreen`/`GroupManageViewModel` (members/roles), all via `SocialApi` → `SocialRepository`. Home's `ModalNavigationDrawer` (hamburger icon in the top bar's trailing actions) holds New Conversation / Profile / Logout — replaced the old `⋮` overflow menu, which only ever held Logout. The drawer slides in from the end (right) edge: M3 only anchors it to the start edge, so `HomeScreen` flips `LocalLayoutDirection` around it and restores the real direction for the drawer body and the screen. `ProfileScreen`/`ProfileViewModel` show the signed-in user's avatar and display name (the raw userId is no longer shown — `AuthUser` has no friendlier field such as email) with a logout button. Logout from either Profile or the drawer goes through a shared confirmation dialog (`TmLogoutDialog`). Home tiles show relative timestamps (`formatRelativeTime`: today's time / "Yesterday" / weekday / date) and per-tab empty states; group creation is blocked until a name is entered.

### Conversation (Chat)
Real-time direct + group chat, delivered via SignalR WebSocket push (HTTP polling removed). `ConversationScreen` is a tab container: **Chat tab** (live messages) + **Map tab** (see Live Map below).

- **Backend**: `ChatController` (`/api/chat`) — `GET /messages` (cursor-paginated: `beforeOrder`/`limit` query params, returns `MessagesPageDto{Messages (ascending), HasMore, NextCursor}`, fetched newest-first internally then reversed for display), `POST /messages` (send + SignalR broadcast + FCM push), `PUT /read`. `ChatHub` (SignalR, `/hubs/chat`) groups each connection by `UserId` (personal channel, not per-conversation — see the SignalR pattern under Shared Infrastructure). Message IDs are deterministic MD5 of `"{conversationId}/{order}"` (prevents duplicate inserts on retry); unread count = `totalMessages - userLastReadOrder`. After the SignalR broadcast, `SendMessage` also sends an FCM push to other members via `IPushNotificationService`, wrapped in its own try/catch — push is best-effort and must never break message sending. Delivered/seen state is durable: `ChatHub.AckDelivered` persists onto `MessageModel.DeliveredTo` instead of a pure fire-and-forget relay, so a dropped connection no longer leaves a sender's tick stuck at "sent" forever. Live-pushed `NewMessage` payloads now include reply fields (`ReplyToId`, etc.), not just on the initial page fetch. `GET /messages` requires authentication and a conversation-membership check (previously open — conversation IDs are deterministic MD5s, guessable from just two user IDs); the same response now also surfaces the DM peer's read watermark and registers a REST-fetching recipient as delivered, not just a live-push one. `MessageCnt`/`DeliveredTo` writes go through atomic `IncrementAsync`/`AddToSetAsync` primitives on `IDatabaseContext` instead of a read-modify-write `ReplaceOneAsync`, closing a race where concurrent sends/acks could silently clobber each other (see [CODING_STANDARDS.md](CODING_STANDARDS.md#backend-api)). Sends carry a client-generated `ClientMessageId` end-to-end so a retried send is recognized server-side instead of duplicating.
- **Frontend**: `ConversationViewModel` loads the first page on open and exposes pagination via cursor for older pages; live SignalR messages are appended without re-fetching. Messages queued while offline go through `ChatOutboxRepository`, a disk-persisted send queue that survives an app kill and retries when the hub reconnects (`ChatHubLifecycleManager`). `ChatTab` subscribes to live message events filtered by conversation. Push notifications (`TrackMateFcmService`) show a local notification unless the target conversation is the one on-screen (`ActiveConversationTracker`); tapping one clears the tray and opens Home (see `MainActivity.consumeOpenHomeExtra()`), not the specific conversation — same behavior as the Flutter version, for the same reason (a direct deep-link into the conversation screen from just an ID broke title/avatar/back-navigation). `ConversationViewModel`/`ConversationListCache` also resync (re-fetch the newest page) on `ChatHubClient.reconnected` rather than relying purely on live events — a dropped connection previously lost any missed broadcast until the screen was torn down and rebuilt. Outbox sends reuse the same `clientMessageId` across retries so the HTTP response and the live `NewMessage` echo both resolve against the same placeholder bubble instead of duplicating; permanent (4xx) failures surface a terminal FAILED status with tap-to-retry instead of retrying forever indistinguishably from "still trying". The chat UI is split across `ChatTab` (screen + list), `MessageRow` (bubbles, ticks, avatars, dividers), `SwipeToReplyRow`, `ChatInputBar` and `EmojiPicker`. Avatars use the sender's `senderName` (own avatar: the signed-in user's display name, from `ConversationViewModel.user`); tapping a bubble reveals its time and ticks, long-press opens the message actions sheet (below).
- **Membership**: every chat endpoint — read, send, edit, delete, react, thread — gates on the caller's non-deleted `UserConversation` (`ChatController.GetMembershipAsync`); `SendMessage` previously only checked that the conversation existed. `GetConversationMemberIdsAsync` (same rows) is the broadcast/push target set.
- **Edit and delete**: sender-only, no time limit, no extra powers for group admins (`PUT`/`DELETE /api/chat/{cid}/messages/{id}`). Both write through `SetFieldIfAsync` with condition `SenderId == caller && !IsDeleted`, so an edit can't land on a message deleted in the meantime. Delete is "for everyone" and soft: the document stays (`IsDeleted`, `DeletedAt`, text/mentions/reactions cleared) so order, quotes and threads keep working, and clients render a placeholder. Both keep derived text in sync — the conversation's `LastMessagePreview` when it's the newest main-stream message ("Message deleted" on delete), and the quote snapshot (`ReplyToMessageContent`) on every message quoting it, via `SetFieldWhereAsync`; a quote whose snapshot is null while `ReplyToMessageId` is set renders as "Deleted message". Edits send no new push.
- **Reactions**: `PUT .../messages/{id}/reactions {emoji, add}` — idempotent `$addToSet`/`$pull` of a `MessageReaction{UserId, Emoji}` subdocument; a user may add several different emoji. `MessageDto.Reactions` groups them by emoji in first-use order.
- **@mentions**: sends and edits carry `MentionedUserIds`, filtered server-side to current members (never the sender). Mentioned users get a "{sender} mentioned you" push with its own notification tag (`PushKind.Mention`) so it neither replaces nor is replaced by the conversation's collapsed message notification. On the client, mentions are derived from `@Full Name` occurrences in the text at send/edit time (`extractMentions`, longest name first) rather than tracked per pick, and highlighted in bubbles; suggestions appear while typing `@` in groups only.
- **Threads (Google Chat style)**: "Reply in thread" posts with `SendMessageRequest.ThreadRootId`. A thread reply takes its `Order` from the root's `ThreadReplyCnt` (atomic `$inc`) and its id from `"{rootId}/t/{order}"`, and never touches `Conversation.MessageCnt` — so it's excluded from the main stream (`GET /messages` filters `ThreadRootId == null`), from unread counts and from the conversation preview. The root carries the summary (`ThreadReplyCnt`, `LastThreadReplyAt`, `ThreadParticipantIds`), re-broadcast as `MessageUpdated` after each reply. `GET /api/chat/{cid}/threads/{rootId}` returns the root plus a cursor-paginated page of replies. No nesting (a reply can't be a root); quote-replies inside a thread must quote the same thread or its root; deleting a root keeps its replies. Thread-reply pushes go only to the root's sender, earlier participants and mentioned users (`PushKind.ThreadReply`). The swipe-to-quote reply is unchanged and works in both places.
- **Voice messages** (rationale: [DECISIONS.md](DECISIONS.md)): up to 5 min of AAC in an MP4 container (mono, 32 kbps, ~240 KB/min), in chats and threads.
  - **Backend**: `POST /voice-messages` is one multipart request (audio plus duration, a ≤64-bar waveform and the usual reply/thread/`clientMessageId` fields). It goes through the same `ChatController.PostMessageAsync` as text, and audio is stored only once the request is known to be allowed and not a retry. Bytes live in GridFS behind `IVoiceStore`; the message document holds a `VoiceAttachment`. `TextContent` carries a label ("🎤 Voice message (0:12)"), so previews, quotes, pushes and clients that predate voice need no special case — the Android client builds the same label for pending bubbles (`VoiceClip.label`), keep the two in step. Editing is rejected; deleting also removes the audio. `PUT .../played` records a listener in `PlayedBy` and broadcasts `MessageUpdated` the first time.
  - **Recording**: `VoiceComposerViewModel` (one per chat/thread screen, used inside `ChatComposer`) drives `VoiceRecorder`. Hold the mic to record, release to send, slide to cancel, slide up to lock; stopping a locked recording gives a preview. Any interruption (time limit, a call, leaving the app) also ends in the preview, never in a send or a loss.
  - **Sending**: always through `ChatOutboxRepository`, with a pending bubble from the start. Unsent recordings sit in `filesDir/voice_outbox` so they survive the process.
  - **Playback**: `VoicePlayer` is an app-wide singleton, one clip at a time, from `VoiceFileStore`'s download cache (50 MB, wiped on logout). It pauses when the app leaves the foreground — there is no background playback. `VoiceBubble` shows the waveform, speed and listened state (in a group: once every other member has played it); when a clip ends, the next message plays if it is also a voice message.
- **Frontend**: long-press opens `MessageActionsSheet` (`TmModalSheet`): a quick-reaction strip plus the full `EmojiPickerPanel`, then Reply, Reply in thread, Copy, and for own messages Edit and Delete (Delete confirms through `TmConfirmDialog`). `MessageRow` renders the deleted placeholder, an "edited" label, mention highlighting, reaction chips (tap to toggle) and an "N replies" thread chip. `ChatComposer` (reply/edit bar, mention suggestions, `InputBar`, emoji panel) and `MessageList` are shared by `ChatTab` and `ui/thread/ThreadScreen` (route `thread/{conversationId}/{rootId}`, `ThreadViewModel`), which shows the root on top and the replies below with the same live wiring scoped to that root. Edit/delete/react are online-only (result applied locally, the `MessageUpdated` echo is then a no-op); thread replies go through the outbox like any send (`PendingSend.threadRootId`). Both view models apply updates with `applyMessageUpdate`, which also patches quote snapshots locally to match the server.

### Live Map
Live location sharing inside a conversation — the second tab in `ConversationScreen`, for both groups and DMs. Polls member positions every 30 s (`MapViewModel.POLL_INTERVAL_MS`); offers in-app OSRM-based navigation (route + ETA drawn on the map, no Google Maps handoff). Own-position upload is handled globally by `LocationForegroundService`, not by this tab.

- **Backend**: `UserLocation` (one encrypted document per user, `Id = userId` — upsert by primary key, zero index overhead, read and written only through `ILocationStore`) plus `LocationDto` embedded in `GroupMemberDto` so the client gets positions in the same group fetch (`GET /api/social/groups/{id}`). DMs use `GET /api/social/conversations/{conversationId}/location`, which returns the caller and the peer shaped as a 2-entry `GroupMemberDto` list so the client reuses the group-map rendering. Writes go through `PUT /api/social/location` (user-scoped, not group-scoped).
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

All routes are under the API base URL; `[A]` = requires a valid JWT. Every `ChatController` route also requires conversation membership (404 otherwise). Request/response DTOs live in `Api/TrackMate.Domain/DTOs/`.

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
| | `GET /api/social/groups` / `GET /api/social/groups/{id}` [A] | Caller's groups / one group, with member locations (one group: members only) |
| | `POST /api/social/groups` [A] | Create group; caller becomes Admin; posts a system message |
| | `GET /api/social/groups/{id}/members` [A] | Member list (members only) |
| | `POST /api/social/groups/{id}/members` [A] | Bulk-add members (skips duplicates); posts a system message |
| | `PUT /api/social/groups/{id}/members/{userId}` [A] | Change a member's role (Admin only) |
| | `DELETE /api/social/groups/{id}/members/{userId}` [A] | Remove a member (Admin only); soft-deletes their `UserConversation`; posts a system message |
| `ChatController` | `GET /api/chat/{conversationId}/messages?beforeOrder=&limit=` [A] | Cursor-paginated main-stream history (thread replies excluded, deleted messages as placeholders) |
| | `POST /api/chat/{conversationId}/messages` [A] | Send or thread reply (`threadRootId`), with `mentionedUserIds`; idempotent on `ClientMessageId`; broadcast `NewMessage`, FCM push (`chat-send` limit) |
| | `POST /api/chat/{conversationId}/voice-messages` [A] | Send a voice message (multipart, 2 MB max); otherwise as above (`chat-send` limit) |
| | `GET /api/chat/{conversationId}/messages/{messageId}/voice` [A] | Download a voice message's audio (`audio/mp4`) |
| | `PUT /api/chat/{conversationId}/messages/{messageId}/played` [A] | Mark a voice message as listened to; broadcast `MessageUpdated` the first time (`chat-action` limit) |
| | `PUT /api/chat/{conversationId}/messages/{messageId}` [A] | Edit own text message; broadcast `MessageUpdated` (`chat-action` limit) |
| | `DELETE /api/chat/{conversationId}/messages/{messageId}` [A] | Delete own message for everyone (soft); broadcast `MessageUpdated` (`chat-action` limit) |
| | `PUT /api/chat/{conversationId}/messages/{messageId}/reactions` [A] | Add/remove caller's reaction `{emoji, add}`; broadcast `MessageUpdated` (`chat-action` limit) |
| | `GET /api/chat/{conversationId}/threads/{rootId}?beforeOrder=&limit=` [A] | Thread root + cursor-paginated replies |
| | `PUT /api/chat/{conversationId}/read` [A] | Advance read watermark, broadcast `MessagesRead` |
| `DeviceTokenController` | `POST` / `DELETE /api/device-token` [A] | Register / unregister FCM token |

\* No `[Authorize]` attribute (commented out); the action returns `401` itself when `TellMe.UserId` is empty.

## SignalR Events

Hub: `ChatHub` at `/hubs/chat`, JWT via `?access_token=`. Every connection joins a group named after its own `UserId`; servers broadcast to `Clients.Groups(memberIds)`.

| Direction | Name | Sent by | Payload |
|---|---|---|---|
| server → client | `NewMessage` | `ChatController.SendMessage`, `SocialController` (group-created / members-added / member-removed system messages) | `MessageDto` (incl. reply fields, `ClientMessageId`, `ThreadRootId` on thread replies) |
| server → client | `MessageUpdated` | `ChatController` edit, delete, reaction, voice message played, and thread reply (for the root's summary) | Full current `MessageDto` — clients replace by id |
| server → client | `MessagesRead` | `ChatController` `PUT /read` | `{ conversationId, userId, lastReadMessageOrder }` |
| server → client | `MessageDelivered` | `ChatHub.AckDelivered` (to the sender's group only) | `{ conversationId, messageId }` |
| client → server | `AckDelivered` | `ChatHubClient` on receiving a `NewMessage` | persists recipient onto `MessageModel.DeliveredTo` via `AddToSetAsync` |

## Data Model

One Mongo collection per document class, named `typeof(T).Name.ToLower()`. All derive from `RepositoryItem` and are written through `SaveItemAsync` (upsert on `GetId()`).

| Document | `Id` | Key fields |
|---|---|---|
| `AccountModel` | user ID | `FullName`, `Nickname`, `PhotoUrl`, `CreatedAt`, `DeviceTokens` (atomic `$addToSet`/`$pull`) |
| `AuthModel` | MD5 of `"{AuthType}/{Identifier}"` (`AuthHelper.GetAuthId`) | `UserId`, `Type`, `Identifier` (Google `sub`), `DisplayName`, `IsVerified`, `LastUsedAt` |
| `RefreshTokenModel` | SHA-256 hex of the refresh token (legacy rows: the raw token, migrated on next refresh) | `UserId`, `AuthId`, `IsRevoked` (compare-and-set), `ExpiresAt` |
| `Conversation` | MD5 of sorted participant IDs (DM) or the group ID | `LastMessagePreview`, `MessageCnt` (atomic `$inc`), `UpdatedAt` |
| `UserConversation` | MD5 of `"{UserId}/{ConversationId}"` | `Title`, `IsGroup`, `GroupId`, `LastReadMessageOrder`, `IsMuted`/`IsPinned`/`IsArchived`/`IsDeleted` |
| `MessageModel` | MD5 of `"{ConversationId}/{Order}"`; thread replies: MD5 of `"{ThreadRootId}/t/{Order}"` | `SenderId`, `Type` (`MessageType`), `Order`, `TextContent`, `Voice` (`VoiceAttachment{FileId, DurationMs, SizeBytes, Waveform}`), `PlayedBy` (atomic `$addToSet`), `ReplyToMessageId`/`ReplyToMessageContent`, `ClientMessageId`, `DeliveredTo` (atomic `$addToSet`), `SentAt`, `IsDeleted`/`DeletedAt`, `EditedAt`, `Reactions` (`MessageReaction{UserId, Emoji}`, atomic `$addToSet`/`$pull`), `MentionedUserIds`, `ThreadRootId`; on a root: `ThreadReplyCnt` (atomic `$inc`), `LastThreadReplyAt`, `ThreadParticipantIds` |
| `GroupModel` | MD5 of `"group:{creatorId}:{timestamp}"` | `GroupName`, `Members` (`GroupMember{UserId, Role}`), `CreatedBy`, `CreatedAt` |
| `UserLocation` | user ID | `Cipher` (AES-256-GCM of latitude/longitude/accuracy), `LastUpdated` (plaintext) |

Voice audio is the one thing outside this scheme: GridFS bucket `voice` (collections `voice.files`, `voice.chunks`), read and written only through `IVoiceStore`.

Enums (`Models/Enums/`): `AuthType`, `GroupMemberRole`, `MessageType`, `PushKind`.

### Known gaps (flag, don't imitate)
- **User search still scans.** `GET /users/search` loads every `AccountModel` and `AuthModel` and substring-matches in memory (case-insensitive, on display name or username). Every other read filters server-side through `IDatabaseContext.FindAsync`; search needs a text or regex index to do the same.
- **Voice audio is never expired.** It shares the Atlas quota with everything else (~240 KB per recorded minute); only deleting a message frees its audio.
- **No unread state for threads.** Thread replies deliberately don't touch `Conversation.MessageCnt`, so nothing tells a user a thread they follow has new replies other than the push and the root's reply count/time.
- **No secondary indexes.** `FindAsync` filters on non-`_id` fields (`UserConversation.UserId`/`ConversationId`, `AuthModel.UserId`, `UserLocation.LastUpdated`, `GroupModel.Members.UserId`, `MessageModel.ThreadRootId`/`ReplyToMessageId`) run as server-side collection scans. Only the matching documents cross the wire now, but Mongo still reads every document until indexes exist. Adding indexes would be a deliberate departure from the "deterministic IDs instead of indexes" decision ([DECISIONS.md](DECISIONS.md)).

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
| Rate limiter | Policies named in `RateLimitPolicies`, registered in `ServiceExtensions.AddRateLimiting`, applied per action with `[EnableRateLimiting(...)]`. Per IP: `login` (5/min — `signin/oauth`, `refresh`), `app-auth` (30/min — `/api/app/authenticate`). Per user (JWT `UserId`, falling back to IP): `chat-send` (token bucket, burst 10, ~30/min — sending messages and thread replies), `chat-action` (60/min — edit, delete, react, mark voice as played), `location` (6/min — `PUT /location`). No queueing; a reject is `429` with `Retry-After` and a JSON `{ message }` the client snackbar shows. The client's outbox treats a 429 as transient (stays queued) |
| `ILocationStore` / `LocationStore` | The only access path to `userlocation`: encrypts lat/lon/accuracy on save, decrypts to a `GeoPoint` on read (see [Location encrypted at rest](#location-encrypted-at-rest)) |
| `IVoiceStore` / `GridFsVoiceStore` | Voice-message audio in MongoDB GridFS; does no access checks itself, callers do |
| `IFieldEncryptor` / `AesGcmFieldEncryptor` | AES-256-GCM field encryption, key from `LocationEncryption:Key`; fails startup if the key is missing or not 32 bytes |
| `RunStartupMigrations` | `ServiceExtensions.RunStartupMigrationsAsync`, awaited in `Program.cs` between `Build()` and `Run()` so data is migrated before any request is served. Today: `LocationEncryptionMigration` (encrypts legacy plaintext locations). Every migration must be idempotent |

### Frontend (`Client/android-native/app/src/main/java/com/trackmate/app/`)

| Component | Purpose |
|---|---|
| `TrackMateApp` | `@HiltAndroidApp` `Application` — starts app-wide lifecycle managers before any screen renders |
| `MainActivity` | Single Activity; hosts the Compose `NavHost` + `UpdateOverlay`/`GlobalErrorSnackbarHost`/`LocationResolutionPrompt` siblings |
| `NetworkModule` | Hilt module — four qualified OkHttp/Retrofit clients: `@MainClient` (authenticated), `@RefreshClient` (sign-in/refresh/app endpoints, no auth), `@WebSocketClient` (raw SignalR socket), `@OsrmClient` (public routing server) |
| `AuthInterceptor` / `TokenAuthenticator` | Add the Bearer header / handle 401 → refresh → retry (OkHttp `Authenticator`) |
| `GlobalErrorInterceptor` / `GlobalErrorBus` / `GlobalErrorSnackbarHost` | Non-silent API errors surfaced as a global snackbar; opt out per-call with `SilentError` |
| `TokenStore` | Encrypted token persistence (`androidx.security` + DataStore) |
| `ChatHubClient` / `ChatHubLifecycleManager` | Raw WebSocket SignalR client (`newMessages`, `messagesRead`, `messageDelivered`, `messageUpdated`, `reconnected` flows) + app-wide connect/disconnect lifecycle |
| `LocationForegroundService` / `LocationLifecycleManager` | Background GPS upload foreground service + its app-wide start/stop lifecycle |
| `LocationAvailabilityMonitor` / `LocationResolutionViewModel`+`LocationResolutionPrompt` | Tracks OS location toggle + permission state; re-triggers the native "turn on location" resolution dialog any time the toggle is switched off mid-session |
| `PushTokenLifecycleManager` | Registers/unregisters the FCM device token as sign-in state changes |
| `ChatOutboxRepository` | Disk-persisted send queue: text that failed offline, and every voice message (main stream and threads). Retries on connectivity, hub reconnect, and a growing 15 s–5 min delay while anything is queued; a 429 stays queued |
| `VoiceRecorder` / `VoicePlayer` / `VoiceFileStore` (`core/audio/`) | Record, play and store voice clips — see Voice messages above |
| `ChatComposer` / `MessageList` / `MessageActionsSheet` (`ui/conversation/`) | Chat UI shared by `ChatTab` and `ThreadScreen` — composer with reply/edit bar and @mention suggestions, the reversed message list, and the long-press actions sheet |
| `ConversationListCache` | Shared in-memory conversation list; re-fetches on every live main-stream `NewMessage`, `MessagesRead`, edit/delete `MessageUpdated`, and hub reconnect |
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
