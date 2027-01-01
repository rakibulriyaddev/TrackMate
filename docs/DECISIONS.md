# Decision Records

Why things are the way they are — architecture/process choices that aren't obvious from reading the code alone. Newest first. When a decision is reversed or superseded, add a new entry rather than editing the old one, so the history stays legible.

---

### 2027-01-01 — Release signing key replaced from 2.18.0
**Decision**: releases from 2.18.0 on are signed with a new key (cert SHA-1 `6A:5F:48:FC:76:6E:3A:1D:64:D3:22:C3:03:4A:0D:3E:BE:27:C6:4C`). `applicationId` stays `com.trackmate.app`.
**Why**: the previous key (SHA-1 `1C:EE:2C:DA:6E:64:75:BC:FC:0F:EC:60:33:BB:61:21:7C:FC:26:49`) existed only on a computer that was lost, and was in no backup. The app isn't on Play Store, so there is no Play key reset to use.
**Consequences**:
- Android refuses to install 2.18.0 over an older version. Existing users uninstall and reinstall once; their data is on the server.
- The in-app updater can't carry 2.17.x users across, so the API shouldn't report 2.18 or higher until they've been told — they would be offered an update that fails to install.
- The new SHA-1 has to be registered for Google Sign-In.
- Keep the key backed up in at least two places ([WORKFLOWS.md](WORKFLOWS.md)).

---

### 2027-01-01 — Voice messages: GridFS storage, AAC audio, text label
**Decision**:
- **Storage**: audio is kept in MongoDB GridFS behind `IVoiceStore` (owner's choice), not on the VM's disk or in object storage.
- **Format**: AAC in MP4, mono, 32 kbps, 5 minutes at most.
- **Text label**: a voice message also stores "🎤 Voice message (0:12)" as its `TextContent`.
- **One request**: audio and metadata are sent together rather than as "upload, then send".
- **Always through the outbox**: voice sends never take the direct path text uses first.

**Why**:
- **GridFS**: one database backup covers messages and audio, and there is no new account, credential or dependency (it's part of `MongoDB.Driver`). Cost: it uses Atlas quota, about 35 hours of audio per 512 MB. `IVoiceStore` keeps a later move to object storage to one class.
- **AAC over Opus**: `MediaRecorder` encodes Opus only from API 29 and minSdk is 26.
- **Label**: previews, quotes, pushes and already-installed clients handle voice messages without changes, so no forced update is needed.
- **One request**: the existing `ClientMessageId` check then covers retries, and there are no uploaded-but-never-sent files to clean up.
- **Outbox**: an upload is slow enough to need a pending bubble, and a failure must not lose the recording. This exposed gaps in the queue that text rarely hit, now fixed: items added during a flush were skipped, nothing retried a 5xx/429/timeout on a stable connection, and a reconnect mid-send could list one message twice (a crash, since the list is keyed by id).

---

### 2026-11-26 — Removing a group member soft-deletes their conversation row
**Decision**: `SocialController.RemoveMember` now also sets `IsDeleted`/`DeletedAt` on the removed user's `UserConversation` for the group (via `$set`, not a row delete) and posts a "<name> removed." system message, sent to the removed user too. Group reads (`GET /groups/{id}`, `/groups/{id}/members`) became members-only.
**Why**:
- **The bug**: removal only dropped the user from `GroupModel.Members`, but every chat path — membership checks, SignalR broadcast targets, push recipients — is keyed on `UserConversation`. A removed member could keep reading, posting and receiving live events and pushes.
- **Soft delete, not delete**: `BulkAddMembers` re-adds with a fresh `SaveItemAsync`, which overwrites the row with `IsDeleted = false`, so re-adding just works and nothing else needs a "was this user ever here" check.
- **Group reads**: they returned every member's location to any signed-in user who knew a group id — unacceptable once locations are treated as sensitive (see the encryption entry below).

**Commit**: `b4e0ca8`.

---

### 2026-11-26 — Chat gets edit/delete, reactions, @mentions and Google Chat-style threads
**Decision**:
- **Edit/delete**: sender-only, no time limit, no extra powers for group admins (owner's choice). Delete is "for everyone" and soft — the document stays as a placeholder.
- **Threads**: a reply in a thread takes its `Order` from a counter on the root (`ThreadReplyCnt`, id `"{rootId}/t/{order}"`) instead of from `Conversation.MessageCnt`, so it stays out of the main stream, unread counts and the conversation preview. The existing swipe-to-quote reply is kept alongside threads.
- **One update event**: edits, deletes, reactions and thread summaries all broadcast the full message as a single `MessageUpdated` event.
- **No end-to-end encryption** for now.

**Why**:
- **Soft delete**: keeps order gaps, quotes and threads coherent; a hard delete would orphan thread replies and leave quotes pointing at nothing. Quote snapshots are nulled on delete so deleted text doesn't survive in other messages.
- **Separate thread counter**: reusing `MessageCnt` would have made every thread reply bump everyone's unread count and the deterministic main-stream id scheme (`"{conversationId}/{order}"`) would need gaps the main list then has to hide. A per-root counter keeps both ids deterministic and the main stream untouched. Cost: no unread state for threads yet (listed as a known gap in [ARCHITECTURE.md](ARCHITECTURE.md#known-gaps-flag-dont-imitate)).
- **Mentions derived from text**: the client computes `MentionedUserIds` from `@Full Name` occurrences at send/edit time instead of tracking each pick, so deleting or retyping a mention, or editing, can't leave the id list out of sync with the text. The server still filters to current members.
- **One full-state event**: clients replace by id, so there's no per-change payload to keep in sync between server and client, and a missed event is fixed by the existing reconnect resync.
- **No E2E**: it would break server-side push previews, quote snapshots, conversation previews and any future search, and needs per-device key management — a project of its own.

**Commit**: `ae8d4b6` (backend), `bb468ad` (Android).

---

### 2026-11-26 — Security hardening: hashed refresh tokens, per-user rate limits, encrypted locations
**Decision**:
- **Refresh tokens** are stored only as their SHA-256 hex (UTF-8 bytes). Pre-hashing tokens are accepted once through a fallback lookup and rotated, then the fallback is removed after 2026-12-31. Revocation is a compare-and-set (`SetFieldIfAsync`).
- **Rate limiting** moved after `UseAuthentication` and gained per-user policies (`chat-send`, `chat-action`, `location`) plus `app-auth` on `/api/app/authenticate`. Rejections carry `Retry-After` and a JSON message.
- **User locations** are encrypted at rest with AES-256-GCM (userId as associated data) behind `ILocationStore`; `LastUpdated` stays plaintext. A startup migration encrypts legacy rows before Kestrel listens. Nearby search filters freshness in Mongo and distance in the API.

**Why**:
- **Hashing**: tokens have 512 bits of entropy, so a plain hash (no pepper) is enough to make a database leak unusable as sessions. The legacy fallback avoids logging every user out on deploy. The compare-and-set closes a race where two concurrent refreshes with one token both got a new pair.
- **Rate limiter placement**: before authentication `context.User` is empty, so a per-user partition was impossible; the IP-keyed `login` policy is unaffected by the move.
- **Encryption scheme**: MongoDB's automatic field encryption needs Enterprise/Atlas (dev runs Community) and range-queryable encryption needs Atlas Queryable Encryption, so explicit app-side AES-GCM was the portable choice. Losing the old lat/lon bounding-box query is acceptable at current scale; the alternative — a plaintext coarse geohash for a database-side prefilter — would leak each user's rough area, and was rejected. It protects dumps, backups and leaked connection strings, not a compromised API host.

**Commit**: `610048a`, `a5f69a7` (tokens), `16dc3a2` (rate limits), `e9f9df2` (locations).

---

### 2026-10-03 — Chat moved to a teal/green accent; Manrope replaces Inter
**Decision**:
- **Chat accent**: chat content has its own `chatAccent` token family (teal `#0B7A70`, light + dark). Own bubbles use a teal→green gradient. The composer, reply accents and emoji selection use the teal accent. The conversation top bar, the Chat/Map toggle and the map stay on the navy brand.
- **Font**: Manrope (SIL OFL, google/fonts `ofl/manrope`) replaces Inter. It is bundled as a single variable TTF (`res/font/manrope_variable.ttf`, ~165KB), and `ManropeFamily` pins four weights through the `wght` axis.

**Why**:
- **User preference**: after living with the 2026-10-02 look, the owner disliked the navy chat bubbles and Inter. The rest of that design system is unchanged: tokens, components, the navy brand and dark mode.
- **Separate chat tokens**: the change is limited to chat and is still a one-place edit. Screens keep reading tokens and do not use hex values. Both bubble stops keep white text at ≥4.5:1 contrast.
- **Variable font**: minSdk 26 means font variations apply on every device. One variable file is about a tenth the size of four static Inter weights, and it still renders on the first frame with no Play Services dependency.

---

### 2026-10-02 — UI unified on one navy design system; dark mode enabled; Inter bundled
**Decision**:
- **Design system**: replaced the nine per-screen private color objects with a single token layer (`ui/theme/` — `TrackMateColors` light + dark, Inter type scale, shapes, spacing) and a shared component library (`ui/components/`). Every screen was migrated onto both.
- **Brand color**: the brand is the navy/indigo family (`#2C4A8F`) that Home, Groups, Add Conversation, Profile and Login already used. Chat's olive-green palette with its serif title and Splash's cyan accents were dropped. Splash keeps its dark-navy look in both themes, now tinted with navy "glow" tokens.
- **Dark mode**: `TrackMateTheme` follows the system light/dark setting.
- **Font**: Inter (SIL OFL, rsms/inter v4.1) is bundled as four static TTFs in `res/font/`. It is not loaded through the downloadable Google Fonts provider.
- **Text and layout**: UI text moved into `strings_<screen>.xml`, and the activity runs edge-to-edge.

**Why**:
- **Consistency**: three unrelated palettes made the app read as three different products, and every screen re-implemented the same avatar, buttons and state views slightly differently. One token layer plus shared components makes visual changes one-place edits.
- **Dark mode was safe to reverse**: the app had been deliberately light-only, per the old `AppTheme.kt` header comment. The reason was that screens hardcoded light palettes, so only stock-themed widgets flipped dark — a half-dark, half-light app. With every screen on `TrackMateTheme.colors`, both themes render consistently, so that reason no longer applies.
- **Bundled font**: a bundled font renders on the first frame with no Play Services dependency or Roboto flash, for about 1.6MB of APK.
- **Edge-to-edge**: targetSdk 35 forces edge-to-edge on Android 15 anyway, so handling the insets explicitly was required regardless.

**Commit**: `61ec58e` (foundation) through `cf95ac0` (dark mode enabled).

### 2026-08-31 — Native port's location re-prompt gap closed
**Decision**: Added `LocationAvailabilityMonitor.serviceEnabled` (a standalone `StateFlow`, separate from the existing permission-folded `available`) plus two new classes — `LocationResolutionViewModel` and `LocationResolutionPrompt` (`ui/location/`), mounted as a fourth root-level sibling in `MainActivity` alongside `UpdateOverlay`/`GlobalErrorSnackbarHost`. Together they re-trigger Play Services' native "Turn on device location?" resolution dialog (the same one Google Maps shows) any time the OS location toggle is switched off during an already-running session, not just at the one-time Splash gate. Two guard flags (`hasEverBeenEnabled`, `promptedForCurrentOutage`) prevent double-prompting alongside Splash's own gate and cap re-prompting to once per continuous off-stretch. The trigger fires on two paths: a foreground true→false edge on `serviceEnabled`, and a `ProcessLifecycleOwner` foreground-resume check (same idiom as `ChatHubLifecycleManager`'s existing force-reconnect-on-resume) for the case where location was switched off while the app was minimized — a resolution dialog cannot appear over a backgrounded app at all, so resume is the earliest point it validly can.
**Why**: The 2026-07-25 entry below documented this re-prompt behavior for the Flutter client, but the native Kotlin rewrite only ever ported the one-time Splash gate — toggling location off mid-session silently stopped `LocationForegroundService` with zero user-facing prompt. Closing this restores the original "location must stay on for the app's entire session" intent for the native app, not just at cold start.
**Commit**: `23df5cc`.
**Supersedes (partially)**: closes the native-port gap left open by the 2026-07-25 entry below — that entry's Flutter-era behavior description still stands as historical context for *why*, this is the native equivalent landing.

### 2026-08-30 — Chat message-status races closed; `GET /messages` authorization gap closed
**Decision**: `Conversation.MessageCnt` increments and `MessageModel.DeliveredTo` appends now go through new atomic `IncrementAsync`/`AddToSetAsync` primitives on `IDatabaseContext` (`ChatController`, `ChatHub.AckDelivered`, `SocialController`'s two system-message paths) instead of a read-modify-write `ReplaceOneAsync` on the whole document. `GET /api/chat/{id}/messages` now requires `[Authorize]` plus a conversation-membership check. Sends also carry a client-generated `ClientMessageId` end-to-end (request → `MessageModel` → broadcast) so an ambiguous-timeout retry is recognized server-side instead of creating a duplicate message; the same response now surfaces the DM peer's read watermark and registers a REST-fetching recipient as delivered, not just a live-push one.
**Why**: Two concurrent writers computing the same deterministic message ID (or two concurrent delivery acks) could silently overwrite each other under the old full-document replace. Separately, `GET /messages` had no auth check at all, and DM conversation IDs are deterministic MD5s computable offline from two user IDs — anyone who knew a pair of user IDs could read that DM's full history with no token.
**Commit**: `9c39170`.

### 2026-08-30 — Chat client now actually resyncs on reconnect; outbox sends made idempotent
**Decision**: `ConversationViewModel`/`ConversationListCache` subscribe to `ChatHubClient.reconnected` and re-fetch the newest page, instead of relying purely on live SignalR events. Outbox retries now reuse a single `clientMessageId` across attempts, resolved against the same placeholder bubble by both the HTTP response and the live `NewMessage` echo; permanent (4xx) failures surface a terminal FAILED status with tap-to-retry instead of retrying forever.
**Why**: The hub carries no backlog — any broadcast missed during a disconnect was gone until the conversation screen was torn down and rebuilt, which contradicts the 2026-07-26 "delivered/seen state made durable" entry below (see its Superseded note). Ambiguous-timeout retries with no idempotency key could also produce two or three duplicate message bubbles once a send that looked like it failed had actually succeeded.
**Commit**: `3619f68`.

### 2026-08-30 — SignalR hub reconnect made indefinite and self-healing
**Decision**: `ChatHubClient`'s reconnect loop no longer caps at 3 attempts with a flat 5s delay and then permanently giving up; it now backs off 5s → 10s → 20s → 40s → 60s and holds at 60s indefinitely. Foreground-resume and connectivity-regain still force an immediate reconnect on top of that (for cases like Doze suspending the wait that the internal loop alone can't cover). Previously-silent failure paths (connect failures, malformed hub frames) now log.
**Why**: A hub that died while the app stayed foregrounded with good connectivity (e.g. a server restart) never recovered on its own — messages stopped arriving live until the conversation screen was left and re-entered, forcing a REST refetch.
**Commit**: `3c40aad`.

### 2026-08-28 — Map tab switched from CartoDB Voyager tiles to osmdroid's built-in Mapnik
**Decision**: `MapTab.kt`'s `MapView` now calls `setTileSource(TileSourceFactory.MAPNIK)` instead of a custom `XYTileSource` pointed at CartoDB's Voyager raster tiles (`basemaps.cartocdn.com`).
**Why**: CARTO started gating that endpoint behind an API key; unauthenticated requests came back as a "API KEY REQUIRED" watermark tile instead of imagery, tiled across the whole map. Mapnik (standard OSM) is osmdroid's built-in default, free and keyless, so it sidesteps needing any provider account at all.
**Commit**: `cada482`.

### 2026-08-26 — Native client's release signing wired up
**Decision**: Added `signingConfigs.release` to `Client/android-native/app/build.gradle.kts`, reading `key.properties` (rootProject-relative) the same way the old Flutter project did — falls back to debug signing if the file is absent. Verified with a real `assembleRelease`: output is signed with APK Signature Scheme v2 (single signer, cert SHA-1 `1C:EE:2C:DA:6E:64:75:BC:FC:0F:EC:60:33:BB:61:21:7C:FC:26:49` — see [WORKFLOWS.md](WORKFLOWS.md)).
**Why**: Closes the gap noted in the previous entry — the keystore had been carried over from the Flutter project but nothing in `build.gradle.kts` read it yet, so release builds were unsigned.
**Commit**: (pending — see git log for the actual hash).

### 2026-08-25 — Flutter client removed; native Kotlin/Compose rewrite is now the only frontend
**Decision**: Deleted `Client/trackmate` (the Flutter project) entirely. `Client/android-native` — a from-scratch Kotlin/Jetpack Compose client built in parallel as a full parity rewrite — is now the sole frontend. Same `com.trackmate.app` applicationId, same Play Store listing, `versionCode`/`versionName` continued from where Flutter left off (13 / 2.9.0).
**Why**: The native rewrite reached full feature parity with the Flutter app; keeping both around after that point was dead weight, not a transition period worth preserving.
**Gotcha**: `upload-keystore.jks`/`key.properties` were gitignored in the Flutter project and not recoverable from git history — copied into `Client/android-native/{,app/}` before deletion, since Play Store ties updates to this same key regardless of which codebase builds the release. `build.gradle.kts` doesn't wire up `signingConfigs` yet, so a release build today is still unsigned — see the `build-release-apk` skill and [WORKFLOWS.md](WORKFLOWS.md).
**Note**: Older decision entries below that name Dart/Flutter files (the Dio interceptor entry, `flutter_foreground_task`, etc.) describe the implementation those decisions were originally made in. Most of the underlying decisions still hold in the native rewrite — e.g. background location is still a foreground service (`LocationForegroundService`) — just ported to different class names, not reversed. Treat those entries as historical context for *why*, not as a description of current files.
**Commit**: `72e95da` (removal); the native rewrite itself landed earlier on this branch (`c710d64` and follow-ups).

### 2026-07-27 — Location gate hard-requires `always`, not `whileInUse`
**Decision**: `LocationStatusMonitor.recheck()` only treats `LocationPermission.always` as satisfying the app-lifetime location gate; `whileInUse` no longer counts. `attemptEnableLocation()` sends a `whileInUse` grant to `openAppSettings()` instead of accepting it.
**Why**: The background foreground service (see 2026-07-26 entry below) must keep uploading location while the app is minimized or swiped closed, which `whileInUse` doesn't permit. Android also only shows the inline "Allow all the time" upgrade dialog once — repeat permission requests silently return `whileInUse` with no UI — so once the one-shot inline prompt is used up, Settings is the only remaining path to `always`.
**Commit**: `69b87ee`.
**Supersedes (partially)**: the 2026-07-25 "Location required app-lifetime again" entry below — that entry gated on "location available" broadly; this narrows the accepted permission level.

### 2026-07-26 — Chat delivered/seen state made durable
**Decision**: `ChatHub.AckDelivered` now persists onto `MessageModel.DeliveredTo` instead of just relaying a fire-and-forget SignalR event; the client also refetches messages/conversation-list on SignalR reconnect.
**Why**: A dropped connection previously left a sender's message tick stuck at "sent" forever — the delivered/seen ack only ever reached currently-connected clients live, with no way to recover missed state after a reconnect.
**Commit**: `d2aec61`.
**Superseded (partially)**: the client-side half of "recover missed state after a reconnect" didn't actually hold — the client never subscribed to a reconnect-resync signal, so anything missed during an outage was gone until the screen was torn down and rebuilt. Closed by the 2026-08-30 "Chat client now actually resyncs on reconnect" entry above; the server-side `AckDelivered`→`DeliveredTo` persistence described here still stands (and was itself hardened for concurrency the same day — see the 2026-08-30 races entry above).

### 2026-07-26 — Background location upload moved to an Android foreground service
**Decision**: `LocationUploadService` no longer runs a plain `Timer.periodic` in the main isolate; it starts/stops an Android foreground service (`flutter_foreground_task`) whose own isolate (`LocationTaskHandler`) performs the GPS-fetch/upload tick.
**Why**: Android suspends or kills app timers once the app is backgrounded or swiped away, so the previous timer-based approach silently stopped uploading location outside the foreground session — undermining the app-lifetime location-sharing feature. A foreground service is the supported way to keep a background task alive independent of the main engine.
**Commit**: `a7fbead`.

### 2026-07-26 — Legacy `app-release.apk` compat mirror removed
**Decision**: Deleted the fixed `app-release.apk` file from `oracle:/var/www/trackmate-downloads/` and stopped the `build-release-apk` skill's mirror-copy step. Server now only ever holds versioned `trackmate-X.Y.Z.apk` archives (last 3, pruned by mtime).
**Why**: The compat mirror below existed to keep pre-versioning clients auto-updating; no such client remains in the field, so the fixed file was pure upload/prune overhead with no consumer.
**Commit**: (uncommitted at time of writing).

### 2026-07-26 — APK download URL versioned; legacy fixed name kept as a compat mirror *(superseded same day, see above)*
**Decision**: The in-app updater's download URL is no longer a fixed constant (`app-release.apk`); it's built at runtime from the backend-reported version (`ApiConstants.apkDownloadUrlForVersion()` → `trackmate-X.Y.Z.apk`). nginx keeps the last 3 versioned archives (pruned by mtime in the `build-release-apk` skill's upload step) instead of one file always overwritten. The old fixed `app-release.apk` name is still uploaded every release, always mirroring latest.
**Why**: Already-installed clients built before this change have the fixed URL hardcoded and can never construct a versioned filename — dropping the fixed file would 404 their update check permanently, with no way to recover short of manual sideload. Keeping both avoids a breaking migration: new clients get precise per-version files (useful for rollback), old clients keep auto-updating through the fixed name indefinitely.
**Commit**: `375d2e1`.

### 2026-07-25 — Location required app-lifetime again; splash gates on it
**Decision**: Location must be on for the app's entire session, not just on the Map tab. `LocationStatusMonitor` re-triggers Android's native "Location Accuracy" prompt any time the OS service toggle is switched off, and `SplashScreen` blocks handoff to home/login until location is available. Home's dismissable reminder banner and the Map tab's hard-gate overlay were both removed — redundant once splash enforces it up front.
**Why**: Sharing where you are is TrackMate's core feature, not a per-tab convenience — degrading gracefully elsewhere (per the 2026-07-12 non-blocking decision below) left too many sessions running with stale/no location. Using the OS's own resolution dialog (via the `location` package's `requestService()`) instead of a custom in-app dialog/deep link to Settings keeps the ask familiar (same dialog as Google Maps) and one tap instead of a full Settings detour.
**Commit**: `adb2053`, `b3a7959`.
**Supersedes**: the 2026-07-12 "Location awareness made non-blocking except on Map" entry below, and re-opens the location-gating half of "Cold start gates on location + auth" (also below) — both no longer hold.

### 2026-07-13 — HTTPS-only, everywhere
**Decision**: Enforce HTTPS across backend and client; no plaintext HTTP fallback.
**Why**: Closing a real gap before wider release — mixed HTTP/HTTPS paths existed from dev-mode shortcuts.
**Commit**: `66a69b0`.

### 2026-07-12 — `applicationId` renamed to `com.trackmate.app`
**Decision**: Android `applicationId` changed for Play Store submission; distribution moved to Play Store internal testing rather than a custom in-app update-check mechanism.
**Why**: Play Store handles update distribution/signing for free; building a custom update-check endpoint would duplicate that for no benefit. See [WORKFLOWS.md](WORKFLOWS.md) for the full versioning/signing process.
**Gotcha**: Google Sign-In client ID is coupled to the signing certificate — changing `applicationId` or signing config requires re-issuing OAuth client IDs (see `8fab362 fix(oauth): swap Google Web client ID to freshly issued one`, same day).
**Commit**: `f519e9a`.

### 2026-07-12 — Cold start gates on location + auth; signup flow dropped
**Decision**: App startup blocks on a location-permission check and an auth check before showing any screen; the separate email/password signup flow was removed entirely.
**Why**: Consistent with the OAuth-only auth decision below — signup is meaningless once account creation happens implicitly on first Google Sign-In. Location gating centralizes a check every downstream feature (map, location upload) needs anyway.
**Commit**: `294481b`, docs `7630e09`.
**Superseded (location-gating part only)**: the location-gating half of this decision was dropped, then reinstated by the 2026-07-25 "Location required app-lifetime again" entry above — startup once again blocks on location, not just auth/version. The signup-flow removal in this entry is still current.

### 2026-07-12 — Location awareness made non-blocking except on Map
**Decision**: Location permission is only hard-required when the user opens the Map tab; elsewhere the app degrades gracefully without it.
**Why**: Original all-or-nothing gate blocked users from chat/social features they didn't need location for.
**Commit**: `7d95cd9`, docs `70d2ee6`.
**Superseded**: see the 2026-07-25 "Location required app-lifetime again" entry above — location is hard-required app-lifetime now, not just on Map.

### 2026-07-12 — OAuth-only authentication (no password auth)
**Decision**: Google Sign-In is the only auth method. No password login/registration. Accounts are created implicitly on first successful OAuth sign-in.
**Why**: Simpler security surface (no password storage/reset flows to build or secure) and less onboarding friction. This reversed an earlier password-based design (`93d8299 feat(auth): enforce strong password policy` from 2026-05, later fully removed).
**How it's implemented**: `IOAuthProviderFactory` maps a provider name to an `IOAuthProvider` — adding a second provider (e.g. Apple Sign-In) means registering another implementation, not touching `AuthService`. See [ARCHITECTURE.md](ARCHITECTURE.md).
**Commit**: `8683845` (docs sync), earlier implementation across `85c3caa`, `0aab2f3`, `ab41ece`, `23ae966`.

### 2026-05-31 — Google Sign-In: Android-only, no web client platform
**Decision**: Dropped web platform support from Google Sign-In config; Android-only.
**Why**: App ships Android-only (see `run-client.bat` targets `-d android`, changed from Chrome the same period) — web OAuth config was unused surface area.
**Commit**: `23ae966`.

### 2026-05-02 — Errors surfaced via a single global Dio interceptor
**Decision**: Centralized user-facing error snackbars in one Dio interceptor (`AuthApiClient.setupErrorInterceptor`) instead of each screen/provider handling its own error display.
**Why**: Avoids every feature reimplementing "turn this DioException into a snackbar." Per-request opt-out (`Options(extra: {'silent': true})`) covers cases needing custom handling.
**Commit**: `25e8757`.

### 2026-05-01 — One class per file in `TrackMate.Domain`
**Decision**: Domain-layer classes (models, DTOs, enums) each get their own file; enums moved to a `Models/Enums/` subfolder.
**Why**: Readability/navigability as the domain layer grew — multiple unrelated types in one file made it hard to find things.
**Commit**: `8a899fa` (split), `274cf69` (enums subfolder), `c952637` (removed a redundant overload surfaced by the split).

### 2026-05-01 — Knowledge Graph reorganized feature-first, not layer-first
**Decision**: Docs organized as `KnowledgeGraph/<NN_Feature>/{backend,frontend}/` instead of separate top-level backend/frontend trees.
**Why**: A full user-flow (e.g. sending a chat message) previously required jumping between disconnected backend and frontend doc trees. Feature-first keeps both halves of one flow adjacent.
**Commit**: `e8d2009`.
**Superseded**: 2026-07-24 — KnowledgeGraph replaced with a flat `docs/` set (`ARCHITECTURE.md`, `CODING_STANDARDS.md`, `DECISIONS.md`, `WORKFLOWS.md`) referenced from root `CLAUDE.md`, to make the repo fully AI-agent-driven without a per-feature vault.

### (undated, foundational) — Deterministic MD5 IDs + upsert-first Mongo writes
**Decision**: Document IDs are MD5 checksums of a composite natural key (not ObjectId/GUID); all writes go through `ReplaceOneAsync(IsUpsert=true)` with no separate insert path.
**Why**: Eliminates secondary unique indexes and insert-vs-update branching — the ID is derivable from the data itself, so "does this document exist" never needs to be checked before a write.
**How**: See [ARCHITECTURE.md](ARCHITECTURE.md) and [CODING_STANDARDS.md](CODING_STANDARDS.md) for the code pattern.

### (undated, foundational) — `TellMe` ambient request context
**Decision**: Caller identity (user ID, etc.) is exposed via a static ambient accessor (`TellMe`) populated by `RequestContextMiddleware` right after authentication, rather than threading it through every method signature.
**Why**: Avoids plumbing the current-user ID through every service/repository call in a request chain.
**Gotcha**: Middleware order matters — must run after authentication, before authorization. See [ARCHITECTURE.md](ARCHITECTURE.md).
