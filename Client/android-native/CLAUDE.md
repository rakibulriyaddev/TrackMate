# CLAUDE.md — Client/android-native/

Frontend-specific guidance. Repo-wide context, feature map, and architecture live in [../../docs/ARCHITECTURE.md](../../docs/ARCHITECTURE.md) — read that first. This file is quick reference for working inside the native Android client only.

## Project layout
Single `app` module, package `com.trackmate.app` (`app/src/main/java/com/trackmate/app/`), layered by concern:
- `core/` — network (OkHttp/Retrofit clients, auth/error interceptors), storage, util, audio (voice recorder/player/files)
- `data/` — `remote/` Retrofit APIs + DTOs, `repository/`, `realtime/` SignalR client
- `domain/model/` — plain data classes
- `ui/<feature>/` — Compose screens + colocated `@HiltViewModel`s (large screens split into sibling files)
- `ui/theme/` — design tokens (`TrackMateTheme.colors`, Manrope type scale, `TmShapes`, `TmSpacing`/`TmSize`)
- `ui/components/` — shared component library (`Tm*` composables)
- `service/` — foreground location + FCM services

## Commands
```bat
gradlew :app:assembleDebug          :: compile + package (what CI runs)
gradlew :app:testDebugUnitTest      :: JVM unit tests (src/test)
gradlew :app:lintDebug              :: Android Lint — currently fails on a pre-existing NewApi error
```
Or from repo root: `run-client.bat` (adb reverse + installDebug + launch). No device connected → stop at the build; see [../../CLAUDE.md](../../CLAUDE.md).

## Conventions
Full rules: [../../docs/CODING_STANDARDS.md](../../docs/CODING_STANDARDS.md#frontend-clientandroid-native). Highlights:
- MVVM: `@HiltViewModel` with private `MutableStateFlow<XUiState>` / public `StateFlow`; inject everything via Hilt.
- **UI**:
  - **Colors**: only `TrackMateTheme.colors`, no hex in screens. Both light and dark must work.
  - **Type and spacing**: only `MaterialTheme.typography` roles, never `.sp`; `TmSpacing`/`TmSize` for dp.
  - **Components**: `ui/components/` first (`TmTopBar`, `TmAvatar`, `TmPrimaryButton`, `TmLoading`/`TmError`/`TmEmpty`, `TmModalSheet`, `TmListRow`, `TmConfirmDialog`, `TmSnackbarHost`).
  - **Strings**: in `res/values/strings_<screen>.xml` with a screen prefix; shared ones go in `strings.xml`.
  - **Insets**: edge-to-edge. `TmTopBar` handles the status bar; bottom content adds `navigationBarsPadding()`.
  - **Accessibility**: labelled interactive icons, `Role.Button` on custom clickables, 48dp targets.
- Maps: osmdroid (Mapnik tiles), not Google Maps. Overlays go through `MapOverlayController`. Never read an animated value in the AndroidView `update` block; read it at draw time and `invalidate()` instead.

## Known gaps (don't imitate, flag instead)
- `LocationAvailabilityMonitor` calls `LocationManager.isLocationEnabled` (API 28) with minSdk 26 — lint `NewApi` error.
- Test coverage is near zero (only a few JVM unit tests for pure logic under `src/test`; no UI/instrumented tests).

## Why things are this way
See [../../docs/DECISIONS.md](../../docs/DECISIONS.md) — e.g. the 2026-10-02 design-system/dark-mode entry, Flutter → native rewrite, Mapnik tiles.
