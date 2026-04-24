---
title: loading_button.dart
type: file
dart_path: lib/shared/widgets/loading_button.dart
---

# loading_button.dart

## Purpose

Full-width `ElevatedButton` that switches to a centered `CircularProgressIndicator` while `isLoading` is true. Disables `onPressed` during loading to prevent duplicate submissions.

## Key Class

**`LoadingButton`** — `StatelessWidget`

| Param | Type | Default | Description |
|-------|------|---------|-------------|
| `onPressed` | `VoidCallback?` | required | Called on tap; null = disabled |
| `label` | `String` | required | Button text when not loading |
| `isLoading` | `bool` | `false` | Shows 20×20 spinner and disables tap |

## Notes

Uses `SizedBox(width: double.infinity)` to stretch to full column width. The spinner inherits the button's foreground color via `CircularProgressIndicator` with no explicit color.

Used in the auth screens (`LoginScreen`, `RegisterScreen`) and `GroupManageScreen`.
