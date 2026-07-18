---
title: add_conversation_screen.dart
type: file
dart_path: lib/features/home/presentation/screens/add_conversation_screen.dart
---

# add_conversation_screen.dart

## Purpose

Screen for starting a new direct message. The user types a username prefix and results appear in real time. Tapping a result calls `startDm` and navigates directly into the new conversation.

## Key Class

**`AddConversationScreen`** — `ConsumerStatefulWidget`, no constructor params.

## State (`_AddConversationScreenState`)

| Field | Type | Purpose |
|-------|------|---------|
| `_controller` | `TextEditingController` | Search input |
| `_results` | `List<Friend>` | Current search results |
| `_loading` | `bool` | Shows spinner while search is in flight |
| `_error` | `String?` | Set to `'Search failed'` on exception |
| `_startingDmFor` | `String?` | UserId of the row currently opening a DM — shows a per-row spinner |

## Key Methods

### `_search(String q)`
Triggered by `TextField.onChanged`:
1. If `q` is empty: clears results and error.
2. Sets `_loading = true`, calls `client.searchUsers(q.trim())`.
3. On success: populates `_results`.
4. On error: sets `_error = 'Search failed'`.

No debouncing — fires on every keystroke.

### `_startDm(Friend user)`
1. Sets `_startingDmFor = user.id` (shows per-row spinner, disables tap).
2. Calls `client.startDm(user.id)`.
3. Invalidates `conversationListProvider` to refresh the home list.
4. Calls `context.pushReplacement(conversationPath, extra: conversation)` — replaces rather than pushes so back-navigation returns to home.
5. On error: shows a floating `SnackBar`.

## UI States

| Condition | Displays |
|-----------|---------|
| `_loading == true` | Centered `CircularProgressIndicator` |
| `_error != null` | Error text message |
| `_results.isEmpty && input is empty` | "Type a username to search" |
| `_results.isEmpty && input is non-empty` | "No users found" |
| `_results.isNotEmpty` | `ListView` of user tiles |

Each tile shows a 46×46 avatar (real photo via `Image.network(user.photoUrl)` with an initials fallback when null/on load error), username (bold), optional full name, and a chevron (or spinner while opening).

## Dependencies

- [[../../data/social_data_provider]] — `socialApiClientProvider`, `conversationListProvider`
- [[../../domain/models/friend]] — `Friend`
- [[../../home_routes]] — `HomeRoutes.conversationPath`
