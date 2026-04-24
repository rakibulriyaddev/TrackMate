---
title: home_routes.dart
type: file
dart_path: lib/features/home/home_routes.dart
---

# home_routes.dart

## Purpose

Defines route path constants for the home feature. Imported by `HomeScreen`, `ConversationScreen`, and the router to avoid magic strings.

## Constants

| Constant | Value | Usage |
|----------|-------|-------|
| `HomeRoutes.home` | `'/'` | Root — the conversation list |
| `HomeRoutes.conversation` | `'/conversation'` | Base path segment |
| `HomeRoutes.addConversation` | `'/add-conversation'` | New DM screen |

## Helper

```dart
static String conversationPath(String id) => '$conversation/$id';
// → '/conversation/{id}'
```

Used when tapping a `ConversationTile` to push the correct route with the conversation ID.
