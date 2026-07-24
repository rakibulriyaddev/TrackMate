# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

TrackMate — real-time location-sharing and group chat mobile app. ASP.NET Core 10 backend (MongoDB, JWT + refresh tokens, SignalR) with a Flutter 3 Android client (Riverpod, GoRouter, Dio). See [README.md](README.md) for feature list and user flow.

## Commands

**Backend** (`Api/`, solution file is `TrackMate.slnx`)
```bat
run-api.bat                                          :: restore + build + run on http://localhost:5001 (behind local nginx on :80)
dotnet restore Api\TrackMate.slnx
dotnet build Api\TrackMate.slnx
dotnet run --project Api\TrackMate.Api\TrackMate.Api.csproj --launch-profile http
```
No test project exists in `Api/` currently.

**Frontend** (`Client/trackmate/`)
```bat
run-client.bat                                       :: flutter run -d android
flutter pub get
flutter analyze                                      :: lint (flutter_lints, see analysis_options.yaml)
flutter test                                         :: run all tests
flutter test test/widget_test.dart                   :: run a single test file
```

**Local environment mirrors the Oracle VM**: locally, nginx sits in front of Kestrel exactly like prod — nginx listens on `:80` and reverse-proxies to Kestrel on `:5001`; prod's nginx on `trackmate.ttzs.live` proxies to Kestrel `:5001` on the Oracle VM the same way. Run the `env-setup-local` skill to install/configure/repair this — full steps live in that skill, not here.

**Android device over USB**: the client's `ApiConstants.baseUrl` is `http://localhost` ([api_constants.dart](Client/trackmate/lib/core/constants/api_constants.dart)), routed through local nginx on `:80`. On a physical device connected via USB, `localhost` resolves to the device itself, not the host machine — run `adb reverse tcp:80 tcp:80` after every USB reconnect/reboot to forward it. On an emulator, use `10.0.2.2` instead (no port needed — nginx is on the default HTTP port `80`). The debug build permits cleartext HTTP to `localhost`/`10.0.2.2` via `android/app/src/debug/res/xml/network_security_config.xml`; release builds block cleartext (real HTTPS via nginx in prod).

**No device connected**: skip run/launch step after code change. No adb, no `flutter run`, no device connect prompt. Code change alone done.

**Release build**: `flutter build appbundle` (uploads to Play Console — see [KnowledgeGraph/_Shared/Release.md](KnowledgeGraph/_Shared/Release.md) for the full process, versioning scheme, and the Google Sign-In package/signing-cert coupling to watch out for).

## Architecture

**`KnowledgeGraph/_index.md` is the source of truth for architecture** — read it first for the feature map, the backend/frontend layering diagram, and the cross-cutting patterns (deterministic MD5 IDs, upsert-first Mongo, `TellMe` ambient context, OAuth-only auth + refresh rotation, SignalR JWT-via-query-param, background location upload). Notes are organized by feature under `KnowledgeGraph/<NN_Feature>/{backend,frontend}/`, each with backend and frontend notes together so a full user flow can be understood without switching folders; `KnowledgeGraph/_Shared/` covers cross-feature infrastructure (DI, MongoDB, GoRouter, Dio, theme, utils).

Quick orientation, not a substitute for the KG:
- Backend is four-project layered: `TrackMate.Api` (controllers, hubs, DI/middleware wiring) → `TrackMate.Application` (interfaces only) → `TrackMate.Infrastructure` (Mongo, OAuth, service implementations) → `TrackMate.Domain` (models, DTOs, helpers, no dependency on the others).
- Client is feature-first: `lib/features/<feature>/{data,domain,presentation}`, plus `lib/core/` (router, providers, constants, shared services) and `lib/shared/` (shared widgets). State is Riverpod, routing is GoRouter.

When code and KG disagree, trust the code and update the KG note — don't propagate the stale version into new work.

**After any code or feature-level change**, suggest the user update the affected `KnowledgeGraph/` note(s) (the `update-kg` skill handles this) so the KG stays the source of truth — don't let it silently go stale.
