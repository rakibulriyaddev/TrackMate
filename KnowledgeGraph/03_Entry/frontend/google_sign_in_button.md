---
title: google_sign_in_button.dart
type: file
dart_path: lib/features/auth/presentation/widgets/google_sign_in_button.dart
---

# google_sign_in_button.dart

## Purpose

Shared widget extracted from [[login_screen]] and [[register_screen]] to eliminate duplicated code. Renders the "Continue with Google" outlined button with a loading spinner or the custom Google logo depending on state.

## Key Classes / Functions

| Class | Description |
|-------|-------------|
| `GoogleSignInButton` | Public `StatelessWidget` — accepts `isLoading` and `onPressed`; renders an `OutlinedButton` full-width at 52 px height |
| `_GoogleLogo` | Private `StatelessWidget` — 20×20 `CustomPaint` wrapping `_GoogleLogoPainter` |
| `_GoogleLogoPainter` | Draws the Google logo as four coloured arc segments with a white circle centre — avoids a third-party asset dependency |

## UI Behaviour

```
isLoading == true  → CircularProgressIndicator (strokeWidth: 2, size: 20×20)
isLoading == false → Row [ _GoogleLogo | SizedBox(12) | "Continue with Google" text ]
onPressed == null when isLoading (button disabled, slightly translucent background)
```

## Notes

`_GoogleLogoPainter` uses the official Google brand hex values: `#4285F4` (blue), `#EA4335` (red), `#FBBC05` (yellow), `#34A853` (green). `shouldRepaint` returns `false` — the logo is static.

## Dependencies

- Used by [[login_screen]] and [[register_screen]]
