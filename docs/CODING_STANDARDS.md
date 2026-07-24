# Coding Standards

Observed conventions actually in use in this repo — follow these for new code rather than introducing a different style. Plumbing details (DI wiring, Mongo context, Dio chain) are documented in [ARCHITECTURE.md](ARCHITECTURE.md); this note is naming/style/error-handling rules only.

## Backend (`Api/`)

**Naming**
- Controllers: `*Controller` (`AuthController`, `SocialController`, `ChatController`, `AppController`).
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

**MongoDB access** — no per-entity repository classes. Controllers/services inject `IDatabaseContext`/`MongoDbContext` directly; collection name is `typeof(T).Name.ToLower()`. Deterministic-ID + upsert pattern (see [ARCHITECTURE.md](ARCHITECTURE.md#deterministic-ids)): a model overrides `RepositoryItem.GetId()` to return a composite key run through `.ChecksumId()` (MD5 hex), e.g. `UserConversation.GetId()` → `$"{UserId}/{ConversationId}".ChecksumId()`. `MongoDbContext.SaveItemAsync` always does `item.Id = item.GetItemId()` then `ReplaceOneAsync(filter, item, new ReplaceOptions{IsUpsert=true})` — same call path for insert and update, so never branch insert-vs-update yourself.

**Config** — single `appsettings.json` + `appsettings.Development.json`, no User Secrets/env-var indirection. Note the JWT signing secret is currently committed in plaintext in `appsettings.json` — this is a known gap, not a pattern to imitate if you're touching auth config; flag it rather than quietly extending it.

**Tests** — no test project exists in `Api/` currently (confirmed: only `TrackMate.{Api,Application,Domain,Infrastructure}` in `TrackMate.slnx`). Don't assume test coverage exists when reasoning about safety of a change.

## Frontend (`Client/trackmate/lib/`)

**Structure** — feature-first: `features/<feature>/{data,domain,presentation}`.
- `data/` — API clients + Riverpod data providers (`chat_api_client.dart`, `chat_messages_provider.dart`).
- `domain/` — plain model classes (`chat_message.dart`, `auth_user.dart`), no logic.
- `presentation/` — `screens/`, `widgets/`, `providers/` (UI-state notifiers, e.g. `auth_provider.dart`).

**Riverpod** — mixed by purpose, not arbitrary:
- Simple `Provider` for stateless clients (`chatApiClientProvider`).
- `AsyncNotifierProvider.autoDispose.family` for list state keyed by an ID (`MessagesNotifier`).
- Plain `AsyncNotifier` for singleton state (`AuthNotifier extends AsyncNotifier<AuthUser?>`).
- No `StateNotifier` usage anywhere — don't introduce it for new state; pick `AsyncNotifier`/`Notifier` per the pattern above.
- Provider variables: `camelCase` + `Provider` suffix (`goRouterProvider`, `chatApiClientProvider`, `messagesProvider`).

**Naming** — files `snake_case.dart`, classes `PascalCase`. Small private presentational widgets are prefixed `_` and live in the same file as their screen (e.g. `_ErrorState` is independently redefined per-file in both `chat_tab.dart` and `home_screen.dart` — this duplication is accepted practice here, not a bug to dedupe unprompted).

**Error handling** — no `Either`/`Result` type. `DioException`s bubble up unmodified through repository → API client → `AsyncNotifier`, surfaced to UI via `AsyncValue.error` and `.when(error: ...)`. Global non-silent errors also get a snackbar via `AuthApiClient.setupErrorInterceptor` + `core/utils/error_utils.dart#getUserFriendlyErrorMessage`. Opt out per-request with `Options(extra: {'silent': true})` when the caller handles its own error UI.

**Dio** — one shared `Dio` instance owned by `AuthApiClient`, reused by every feature API client (`ChatApiClient(ref.read(authApiClientProvider).dio)`). Two interceptors: `setupRefreshInterceptor` (401 → refresh → retry, uses a separate `_refreshDio` to avoid recursive interception) and `setupErrorInterceptor` (snackbar). Don't create a second `Dio` instance for a new feature — inject the shared one.

**GoRouter** — routes centralized in `core/router/app_router.dart`, auth guard watches `authStateProvider`. Per-feature route constants live in `features/<feature>/<feature>_routes.dart`.

**Linting** — `analysis_options.yaml` is stock `flutter_lints/flutter.yaml`, zero custom rules. `flutter analyze` before considering frontend work done.

**Widgets** — screens are `ConsumerStatefulWidget`; root `App` is `ConsumerWidget`; small sub-widgets are private `StatelessWidget`s colocated with their screen. No `StateNotifier`-based widgets.

## Cross-cutting

- Prefer **one class per file** on the backend Domain layer (see decision record in [DECISIONS.md](DECISIONS.md)).
- [ARCHITECTURE.md](ARCHITECTURE.md) is the source of truth for architecture; when code and docs disagree, trust the code and fix the doc.
- When code diverges from a rule in this doc, prefer matching the surrounding file's existing style over "correcting" it unprompted — if the divergence looks unintentional, flag it instead of silently fixing.
