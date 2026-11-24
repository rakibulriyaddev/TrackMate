# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

TrackMate — real-time location-sharing and group chat mobile app. ASP.NET Core 10 backend (MongoDB, JWT + refresh tokens, SignalR) with a native Android client (Kotlin, Jetpack Compose, Hilt, Retrofit/OkHttp). See [README.md](README.md) for feature list and user flow.

## Commands

```bat
run-api.bat       :: backend: restore + build + run on http://localhost:5001 (behind local nginx on :80) — full command set: Api/CLAUDE.md
run-client.bat    :: frontend: adb reverse tcp:8080 tcp:80, then gradlew installDebug and launch on Android
```

**Local environment mirrors the Oracle VM**: nginx `:80` in front of Kestrel `:5001`, same shape as prod. Set up/repair via the `env-setup-local` skill — also installs/checks the required local MongoDB on `:27017` (dev config, prod uses Atlas); `run-api.bat` alone starts but every DB-touching request fails without it. Full detail: [docs/WORKFLOWS.md](docs/WORKFLOWS.md#local-dev-environment).

**Android device over USB**: `localhost` inside the device resolves to itself, not the host — run `adb reverse tcp:8080 tcp:80` after every USB reconnect/reboot (debug build targets device `localhost:8080`) (`run-adb` skill). Emulator: use `10.0.2.2` instead. Full detail: [docs/WORKFLOWS.md](docs/WORKFLOWS.md#local-dev-environment).

**No device connected**: skip run/launch step after code change. No adb, no gradle install, no device connect prompt. Code change alone done.

**Release build**: see [docs/WORKFLOWS.md](docs/WORKFLOWS.md) for the AAB/APK process, versioning scheme, and the Google Sign-In signing-cert coupling to watch for.

**CI**: `.github/workflows/ci.yml` runs backend build + frontend `assembleDebug` (compile-only, no lint/tests) on every push/PR to `main` — see [docs/WORKFLOWS.md](docs/WORKFLOWS.md#continuous-integration).

## Sub-project guidance
- `Api/CLAUDE.md` — backend-specific conventions and quick reference (loaded automatically when working inside `Api/`).
- `Client/android-native/CLAUDE.md` — frontend quick reference: package layout, Gradle commands, MVVM + design-system (tokens, `ui/components`, strings, insets) conventions (loaded automatically when working inside `Client/android-native/`).

## Architecture

**`docs/ARCHITECTURE.md` is the source of truth for architecture** — read it first for the feature map, the backend/frontend layering diagram, and the cross-cutting patterns (deterministic MD5 IDs, upsert-first Mongo, `TellMe` ambient context, OAuth-only auth + refresh rotation, SignalR JWT-via-query-param, background location upload). The full doc set:
- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) — feature map, layering, cross-cutting patterns, shared infrastructure
- [docs/CODING_STANDARDS.md](docs/CODING_STANDARDS.md) — naming/style/error-handling conventions, backend and frontend
- [docs/DECISIONS.md](docs/DECISIONS.md) — why past architecture/process decisions were made
- [docs/WORKFLOWS.md](docs/WORKFLOWS.md) — release, deploy, versioning, local dev environment, CI

These are kept **high-level** — narrative architecture and rationale, not a per-class/per-file reference. For file-level detail, read the code directly, or `Api/CLAUDE.md` / `Client/android-native/CLAUDE.md` for backend / frontend project layout.

When code and `docs/` disagree, trust the code and update the doc — don't propagate the stale version into new work.

**After any code or feature-level change**, suggest the user update the affected `docs/` file(s) so it stays the source of truth — don't let it silently go stale.
