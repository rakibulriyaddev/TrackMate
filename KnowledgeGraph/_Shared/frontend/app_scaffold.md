---
title: app_scaffold.dart
type: file
dart_path: lib/shared/widgets/app_scaffold.dart
---

# app_scaffold.dart

## Purpose

A thin scaffold wrapper that adds a `SafeArea` around the body and conditionally renders an `AppBar`. Intended for screens that want a consistent layout baseline without repeating boilerplate.

## Key Class

**`AppScaffold`** — `StatelessWidget`

| Param | Type | Default | Description |
|-------|------|---------|-------------|
| `body` | `Widget` | required | The screen content, wrapped in `SafeArea` |
| `title` | `String?` | `null` | AppBar title text |
| `showAppBar` | `bool` | `true` | Set to `false` to suppress the AppBar entirely |

## Notes

AppBar is only rendered when both `showAppBar == true` and `title != null`. The `AppBar` uses default Material 3 styling — no custom theming.

In practice most screens define their own `AppBar` directly; this widget is currently not heavily used.
