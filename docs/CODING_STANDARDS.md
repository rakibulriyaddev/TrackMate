# Coding Standards

Observed conventions actually in use in this repo — follow these for new code rather than introducing a different style. Plumbing details (DI wiring, Mongo context, OkHttp/Retrofit chain) are documented in [ARCHITECTURE.md](ARCHITECTURE.md); this note is naming/style/error-handling rules only.

## Backend (`Api/`)

**Naming**
- Controllers: `*Controller` (`AuthController`, `SocialController`, `ChatController`, `AppController`, `DeviceTokenController`). Put `[Authorize]` on every authenticated action or on the class (as `DeviceTokenController` does); `SocialController`'s commented-out `[Authorize]` on `GET conversations` is legacy, not a pattern.
- Services: `*Service` impl + `I*Service` interface (`AuthService` / `IAuthService`), interface in `TrackMate.Application`, impl in `TrackMate.Infrastructure`.
- Mongo documents: suffix `*Model` (`AccountModel`, `GroupModel`, `MessageModel`) — exceptions exist (`Conversation`, `UserConversation`, `UserLocation`) so don't treat the suffix as absolute, but prefer it for new documents.
- DTOs live in `Domain/DTOs/`: `*Dto` for shapes returned to clients (`FriendDto`), `*Request` for inbound bodies (`CreateGroupRequest`, `UpdateLocationRequest`), `*Response` for auth output (`AuthResponse`).
- One class per file (Domain layer convention, see [DECISIONS.md](DECISIONS.md)) — includes enums, which live under `Models/Enums/`.

**Error handling** — no global exception middleware, no `ProblemDetails`, no `Result<T>` wrapper. Per-action try/catch mapping exception type → status code with a plain string body:
```csharp
catch (NotSupportedException) { return BadRequest(...); }
catch (UnauthorizedAccessException) { return Unauthorized(); }
catch (Exception) { return BadRequest(...); }
```
(`AuthController.cs:23-39`). Simple field validation is inline `if` + `BadRequest(...)`/`NotFound(...)` in the controller (`SocialController.cs:138-145`). Domain/service-layer exceptions are thrown from services and caught by the calling controller — don't add try/catch inside services themselves, and don't introduce a global exception filter without discussing it first (would be a real architecture change, not a drop-in).

**DI registration** — all `IServiceCollection`/`WebApplicationBuilder` wiring goes through extension methods in `Api/TrackMate.Api/Extensions/ServiceExtensions.cs` (`AddApplicationServices()`, `AddAuthentication()`, `AddAuthorization()`, `AddRateLimiting()`, `UseApplicationServices()` for the middleware pipeline), called from `Program.cs`. Don't register services ad hoc in `Program.cs` — add to or extend `ServiceExtensions.cs`.

**Async** — every controller/service method is `async Task`. **No `CancellationToken` threading anywhere in the codebase today** — this is the current convention (or lack of one), not an oversight to silently fix. If you add cancellation support, do it deliberately and broadly, not on one endpoint.

**Logging** — no `ILogger` injection in controllers or domain services. `PushNotificationService` (`TrackMate.Infrastructure/Services/PushNotificationService.cs`) is established precedent for `ILogger` in infrastructure services that do external I/O (FCM calls) which can fail silently otherwise — follow that precedent for new infra services in the same shape. Don't add ad hoc logging to controllers/domain services without discussing the convention first; there's no established structured-logging convention at that layer yet.

**MongoDB access** — no per-entity repository classes. Controllers/services inject `IDatabaseContext`/`MongoDbContext` directly; collection name is `typeof(T).Name.ToLower()`. Deterministic-ID + upsert pattern (see [ARCHITECTURE.md](ARCHITECTURE.md#deterministic-ids)): a model overrides `RepositoryItem.GetId()` to return a composite key run through `.ChecksumId()` (MD5 hex), e.g. `UserConversation.GetId()` → `$"{UserId}/{ConversationId}".ChecksumId()`. `MongoDbContext.SaveItemAsync` always does `item.Id = item.GetItemId()` then `ReplaceOneAsync(filter, item, new ReplaceOptions{IsUpsert=true})` — same call path for insert and update, so never branch insert-vs-update yourself. For a field a concurrent writer could also touch (a counter, an append-only list), don't read-modify-write through `SaveItemAsync` — two concurrent full-document replaces can silently clobber each other. Use the atomic `IDatabaseContext` primitives instead: `IncrementAsync` (Mongo `$inc`), `AddToSetAsync`/`PullAsync` (`$addToSet`/`$pull` — the `<T>` overload for string lists, `<T, TItem>` for subdocuments such as `MessageReaction`), `SetFieldAsync` (`$set`) — see `ChatController`/`ChatHub.AckDelivered`'s `MessageCnt`/`DeliveredTo` handling or `PushNotificationService`'s `DeviceTokens` handling for the pattern. When a check and the write must not be split by a concurrent caller (revoke a token only if not yet revoked, edit only if you're the sender and it isn't deleted), use `SetFieldIfAsync(id, condition, field, value)` — a compare-and-set that returns whether the condition held — instead of reading, checking in memory, then writing. `SetFieldWhereAsync(filter, field, value)` is the UpdateMany form (e.g. refreshing the quote snapshot on every message quoting an edited one). Location documents are the exception to "inject `IDatabaseContext` directly": go through `ILocationStore`, which owns their encryption. For reads, filter server-side with `FindAsync(x => …)` (or the sorted/limited `GetItemsAsync` overload). Don't call the unfiltered `GetItemsAsync<T>()` and then `Where` in memory, because that pulls the whole collection on every request. For an ID-list lookup, materialize the IDs to a `List<string>` and write `ids.Contains(x.Id)`, which becomes `$in`.

**Config** — single `appsettings.json` + `appsettings.Development.json`, no User Secrets; prod overrides through environment variables (see [WORKFLOWS.md](WORKFLOWS.md#backend-release-process-oracle-cloud-vm)). Note the JWT signing secret is currently committed in plaintext in `appsettings.json` — this is a known gap, not a pattern to imitate if you're touching auth config; flag it rather than quietly extending it. New secrets follow the `LocationEncryption:Key` shape instead: a dev-only value in `appsettings.Development.json`, nothing in `appsettings.json`, the real value only in the prod env file, and the service that needs it fails startup when it's missing or malformed.

**Tests** — no test project exists in `Api/` currently (confirmed: only `TrackMate.{Api,Application,Domain,Infrastructure}` in `TrackMate.slnx`). Don't assume test coverage exists when reasoning about safety of a change.

## Frontend (`Client/android-native/`)

**Structure** — layered by concern under `com.trackmate.app`: `core/` (network, storage, util), `data/` (`remote/` Retrofit API interfaces + `dto/`, `repository/`, `realtime/` SignalR), `domain/model/` (plain data classes), `ui/<feature>/` (Compose screens + ViewModels colocated), `service/` (Android foreground/FCM services). A near-1:1 port of the old Flutter layout — many files carry a doc-comment naming the exact Dart file they replaced; check that comment before assuming behavior diverged.

**DI** — Hilt. `@HiltAndroidApp` on `TrackMateApp`; `@Module @InstallIn(SingletonComponent::class)` objects (e.g. `NetworkModule`) provide singletons; everything else takes `@Inject constructor(...)`. Don't instantiate a repository/API client manually — inject it.

**State management** — MVVM, no Riverpod equivalent. Each screen has a `@HiltViewModel class XViewModel @Inject constructor(...) : ViewModel()` exposing a private `MutableStateFlow<XUiState>` / public `StateFlow<XUiState>` pair (`val uiState: StateFlow<X> = _uiState.asStateFlow()`), `XUiState` an immutable data class. Mutate via `_uiState.value = ...`/`.copy(...)` inside `viewModelScope.launch { }`. App-wide state that isn't screen-scoped (auth, pending update) lives in small dedicated holder classes (`AuthStateHolder`, `AppUpdateStateHolder`), not a global provider tree.

**Networking** — Retrofit + OkHttp + kotlinx.serialization, four Hilt-qualified clients (`@MainClient`/`@RefreshClient`/`@WebSocketClient`/`@OsrmClient`, see `core/network/NetworkModule.kt`) instead of Flutter's single shared `Dio` + one-off OSRM instance. `AuthInterceptor` adds the Bearer header; `TokenAuthenticator` (OkHttp `Authenticator`) handles 401 → refresh → retry. Add a new endpoint as a Retrofit interface method (`*Api.kt`) bound to whichever qualified client matches its auth requirement — don't build a new OkHttpClient for a new feature.

**Error handling** — no sealed `Result`/`Either` type; exceptions bubble up from the repository into the ViewModel's `try/catch`, surfaced via `XUiState.error: String?`. Global non-silent errors also get a snackbar via `GlobalErrorInterceptor`/`GlobalErrorBus` → `GlobalErrorSnackbarHost` — the native equivalent of the old Dio error interceptor. Opt out per-call with `SilentError` (`core/network/SilentError.kt`).

**Naming** — files/classes `PascalCase.kt` (standard Kotlin — not `snake_case.dart` like the old project). Retrofit interfaces suffixed `*Api`; DTOs under `data/remote/dto/` suffixed `*Dto`/`*Request`/`*Response` mirroring backend naming where applicable; domain models under `domain/model/` are plain `data class`es with no framework dependency.

**Navigation** — Navigation Compose (`androidx.navigation.compose.NavHost`), routes as string constants in a private `Routes` object in `MainActivity.kt`, not GoRouter. No auth-redirect-on-every-navigation guard — the initial destination is decided once by `SplashViewModel`, not re-evaluated per navigation event.

**Widgets/UI** — Jetpack Compose `@Composable` functions under `ui/<feature>/`, `ViewModel` injected via `hiltViewModel()`. The screen composable keeps the feature's name (`HomeScreen.kt`). When a screen file grows past ~500 lines, split its sub-composables into sibling files in the same package (`HomeDrawer.kt`, `MessageRow.kt`, `MapBottomSheet.kt`) as `internal`/`private` composables. Design-system rules (see [ARCHITECTURE.md](ARCHITECTURE.md#ui-design-system)):
- **Colors**: take every color from `TrackMateTheme.colors` and never declare a `Color(0x…)` or private `*Colors` object in a screen. The one exception is third-party brand colors, such as the Google sign-in button. Text on `primary` uses `onPrimary`. Check both light and dark.
- **Type**: use a `MaterialTheme.typography` role and never a literal `fontSize`/`.sp`. Adjust weight or color with `.copy(...)` at the call site.
- **Spacing and shapes**: prefer `TmSpacing`/`TmSize` over literal dp, and `MaterialTheme.shapes`/`TmShapes` over inline `RoundedCornerShape`.
- **Components**: reach for `ui/components/` first: `TmTopBar`, `TmAvatar`, `TmPrimaryButton`, `TmLoading`/`TmError`/`TmEmpty`, `TmModalSheet`, `TmListRow`, `TmConfirmDialog`, `TmSnackbarHost`. If one doesn't fit, extend it or add a private helper in the feature package; don't fork a new look.
- **Insets**: the app is edge-to-edge. Top bars handle the status bar (`TmTopBar` does it for you). Bottom-anchored content adds `navigationBarsPadding()` (plus `imePadding()` near inputs). Don't double-pad content inside a `Scaffold`, which already applies its own insets.
- **Strings**: every user-visible string goes through `stringResource`, kept in `res/values/strings_<screen>.xml` with a screen prefix (`home_`, `chat_`, `map_`). Shared labels (`action_retry`, `cd_back`, …) live in `strings.xml`. A ViewModel that needs a message resolves it through an injected `@ApplicationContext` (`MapViewModel`, `GroupManageViewModel`).
- **Accessibility**: every interactive icon gets a `contentDescription`. Custom clickables pass `role = Role.Button` (or `Role.Tab` for segmented toggles). Touch targets are at least 48dp.
- **State changes**: loading, error and content states crossfade with `AnimatedContent`, and list items use `Modifier.animateItem()`.

**Maps** — `osmdroid`, not Google Maps and not the old `flutter_map`. Don't assume a Google Maps API key is involved. Tile source is osmdroid's built-in `TileSourceFactory.MAPNIK` (standard OSM, free and keyless) — don't reintroduce the CartoDB Voyager raster tiles (`basemaps.cartocdn.com`) tried early on; CARTO now gates that endpoint behind an API key and unauthenticated requests come back as a rejection-watermark tile instead of imagery (see [DECISIONS.md](DECISIONS.md)).

**Linting** — no ktlint/detekt configured. `./gradlew assembleDebug` (compile only) is the current bar for "frontend work done" and what CI/the pre-commit hook run — there's no lint-level gate yet, unlike the old `flutter analyze`. Android Lint (`./gradlew :app:lintDebug`) can be run by hand but currently fails on a pre-existing `NewApi` error (`LocationAvailabilityMonitor.isLocationEnabled`, API 28 vs minSdk 26) — fix that before making lint a gate.

**Tests** — `build.gradle.kts` has JUnit4/Espresso/Compose-UI-test dependencies declared. The only tests so far are JVM unit tests under `src/test/` (`RelativeTimeTest`; `ChatMessageOpsTest` — mention extraction, live-message merge, update application, voice run and listened rules; `WaveformTest`, `VoiceClipTest`, `PendingSendTest`; run with `./gradlew :app:testDebugUnitTest`), and there are no `src/androidTest` files. Pure formatting/logic helpers should get a unit test alongside them. Coverage is otherwise near zero, so don't assume tests protect a change (same caution as the backend, above).

## Cross-cutting

- Prefer **one class per file** on the backend Domain layer (see decision record in [DECISIONS.md](DECISIONS.md)).
- [ARCHITECTURE.md](ARCHITECTURE.md) is the source of truth for architecture; when code and docs disagree, trust the code and fix the doc.
- When code diverges from a rule in this doc, prefer matching the surrounding file's existing style over "correcting" it unprompted — if the divergence looks unintentional, flag it instead of silently fixing.
