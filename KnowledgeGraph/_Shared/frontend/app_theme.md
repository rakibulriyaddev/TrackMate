---
title: app_theme.dart
type: file
dart_path: lib/core/theme/app_theme.dart
---

# app_theme.dart

## Purpose

Defines the global Material 3 theme consumed by `App`. Private constructor prevents instantiation — all access is via static getters.

## Key Class

**`AppTheme`** — `AppTheme._()` (private constructor).

### `lightTheme` → `ThemeData`

| Setting | Value |
|---------|-------|
| Material version | Material 3 (`useMaterial3: true`) |
| Seed color | `#4CAF50` (green) |
| Primary | `#4CAF50` / white on primary |
| AppBar | centered title, zero elevation |
| Input borders | `OutlineInputBorder` with 12px radius, filled |
| Elevated buttons | 12px radius, 24×16 padding |

### `_textTheme`

| Style | Weight / Color |
|-------|---------------|
| `headlineMedium` | Bold, -0.5 letter spacing |
| `bodyLarge` | `Colors.grey.shade800` |
| `labelLarge` | `FontWeight.w600` |

## Dependencies

- Used by [[../../app]] (`AppTheme.lightTheme`)

## Notes

Most screens in TrackMate use their own local design-token classes (e.g. `_K`, `_C`, `_AppColors`) rather than reading from `Theme.of(context)`. This theme primarily affects shared Material widgets like `ElevatedButton` and `TextField` where no custom styling is applied.
