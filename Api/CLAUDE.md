# CLAUDE.md — Api/

Backend-specific guidance. Repo-wide context, feature map, and architecture live in [../docs/ARCHITECTURE.md](../docs/ARCHITECTURE.md) — read that first. This file is quick reference for working inside `Api/` only.

## Project layout
Four-project layered solution (`TrackMate.slnx`):
- `TrackMate.Api` — controllers, SignalR hubs, DI/middleware wiring (`Program.cs`, `Extensions/ServiceExtensions.cs`)
- `TrackMate.Application` — interfaces only (`I*Service`)
- `TrackMate.Infrastructure` — MongoDB, OAuth providers, service implementations
- `TrackMate.Domain` — models, DTOs, enums, helpers; no dependency on the other three layers

## Commands
```bat
dotnet restore Api\TrackMate.slnx
dotnet build Api\TrackMate.slnx
dotnet run --project Api\TrackMate.Api\TrackMate.Api.csproj --launch-profile http
```
Or from repo root: `run-api.bat` (restore + build + run on `http://localhost:5001`, behind local nginx on `:80` — see [../docs/WORKFLOWS.md](../docs/WORKFLOWS.md#local-dev-environment)).

No test project exists in `Api/` currently — don't assume test coverage exists when reasoning about safety of a change.

## Conventions
Full naming/error-handling/DI rules: [../docs/CODING_STANDARDS.md](../docs/CODING_STANDARDS.md#backend-api). Highlights:
- Controllers `*Controller`, services `*Service`/`I*Service`, Mongo documents suffixed `*Model` (exceptions exist).
- Per-action try/catch mapping exception type → HTTP status; no global exception middleware, no `Result<T>`.
- All DI wiring goes through `ServiceExtensions.cs` — don't register services ad hoc in `Program.cs`.
- No `IDatabaseContext`/`MongoDbContext` per-entity repositories — inject directly. Deterministic MD5 IDs + upsert-first writes (`ReplaceOneAsync(IsUpsert=true)`), see [../docs/ARCHITECTURE.md](../docs/ARCHITECTURE.md#deterministic-ids). For a field a concurrent writer could also touch, use the atomic `IncrementAsync`/`AddToSetAsync`/`SetFieldAsync` primitives instead of read-modify-write, and `SetFieldIfAsync` (compare-and-set) when a check and its write must not be split — see [../docs/CODING_STANDARDS.md](../docs/CODING_STANDARDS.md#backend-api).
- `userlocation` is encrypted at rest: read and write locations only through `ILocationStore`, never `IDatabaseContext` directly ([../docs/ARCHITECTURE.md](../docs/ARCHITECTURE.md#location-encrypted-at-rest)).
- Voice-message audio goes only through `IVoiceStore` (GridFS), which does no access checks — gate on membership first.
- Chat endpoints gate on the caller's non-deleted `UserConversation` (`ChatController.GetMembershipAsync`) — new chat endpoints must too. New authenticated endpoints that can be spammed get a per-user policy from `RateLimitPolicies`.
- No `CancellationToken` threading anywhere today — current convention, not an oversight. `ILogger` is used only in infra services doing external I/O (see `PushNotificationService` precedent, not controllers/domain services) — full rule: [../docs/CODING_STANDARDS.md](../docs/CODING_STANDARDS.md#backend-api).

## Known gaps (don't imitate, flag instead)
- JWT signing secret is committed in plaintext in `appsettings.json` (dev-only value; prod overrides via env var, see [../docs/WORKFLOWS.md](../docs/WORKFLOWS.md#backend-release-process-oracle-cloud-vm)).

## Why things are this way
See [../docs/DECISIONS.md](../docs/DECISIONS.md) for rationale on OAuth-only auth, deterministic IDs, `TellMe` ambient context, one-class-per-file, etc.
