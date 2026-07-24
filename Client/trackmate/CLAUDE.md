# CLAUDE.md — Client/trackmate/

Frontend-specific guidance. Repo-wide context, feature map, and architecture live in [../../docs/ARCHITECTURE.md](../../docs/ARCHITECTURE.md) — read that first. This file is quick reference for working inside `Client/trackmate/` only.

## Project layout
Feature-first: `lib/features/<feature>/{data,domain,presentation}`, plus `lib/core/` (router, providers, constants, shared services) and `lib/shared/` (shared widgets). State is Riverpod, routing is GoRouter, HTTP is Dio.

## Commands
```bat
flutter pub get
flutter analyze                                      :: lint (flutter_lints, see analysis_options.yaml) — run before considering frontend work done
flutter test                                          :: run all tests
flutter test test/widget_test.dart                    :: run a single test file
```
Or from repo root: `run-client.bat` (runs `adb reverse tcp:80 tcp:80`, then `flutter run -d android`).

**Android device over USB**: `ApiConstants.baseUrl` is `http://localhost` — on a physical device over USB, `localhost` resolves to the device itself, not the host. Run `adb reverse tcp:80 tcp:80` after every USB reconnect/reboot (`run-adb` skill). Emulator: use `10.0.2.2` instead. See [../../docs/WORKFLOWS.md](../../docs/WORKFLOWS.md#local-dev-environment).

**No device connected**: skip run/launch step after a code change — no adb, no `flutter run`, no device prompt. Code change alone is done.

**Release build**: `flutter build appbundle` / `flutter build apk` — see [../../docs/WORKFLOWS.md](../../docs/WORKFLOWS.md) for the full versioning/signing/distribution process. Never bump `pubspec.yaml` version yourself mid-build — the `update-version` skill owns that, the user runs it manually.

## Conventions
Full naming/state/error-handling rules: [../../docs/CODING_STANDARDS.md](../../docs/CODING_STANDARDS.md#frontend-clienttrackmatelib). Highlights:
- Riverpod picked per purpose: `Provider` for stateless clients, `AsyncNotifierProvider.autoDispose.family` for keyed list state, plain `AsyncNotifier` for singleton state. No `StateNotifier` anywhere — don't introduce it.
- One shared `Dio` instance owned by `AuthApiClient`, reused by every feature's API client (inherits JWT header + 401 auto-refresh). Don't create a second `Dio` instance for a new feature.
- `DioException`s bubble up unmodified to `AsyncValue.error`; no `Either`/`Result` type. Global snackbar via `AuthApiClient.setupErrorInterceptor`, opt out per-request with `Options(extra: {'silent': true})`.
- Files `snake_case.dart`, classes `PascalCase`. Small private widgets prefixed `_`, colocated with their screen (per-file duplication accepted, not a bug).

## Why things are this way
See [../../docs/DECISIONS.md](../../docs/DECISIONS.md) for rationale on OAuth-only auth, Android-only Google Sign-In, the single global Dio error interceptor, etc.
