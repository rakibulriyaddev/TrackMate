---
title: social_data_provider.dart
type: file
dart_path: lib/features/home/data/social_data_provider.dart
---

# social_data_provider.dart

## Purpose

Riverpod provider declarations for the home/social feature. Wires `SocialApiClient` to the shared auth Dio and exposes providers for conversation lists and group members.

## Providers

| Provider | Type | Description |
|----------|------|-------------|
| `socialApiClientProvider` | `Provider<SocialApiClient>` | Creates `SocialApiClient` using `authApiClientProvider.dio` — inherits auth header + 401 refresh interceptor |
| `myProfileProvider` | `FutureProvider.autoDispose<Friend?>` | Fetches the caller's own name + photo via `GET /api/social/me`. Returns `null` if not authenticated. Used to show the caller's real avatar next to their own chat messages (see [[../../05_Conversation/frontend/chat_tab\|chat_tab.dart]]) — since the caller never appears in their own `users/search` results or a DM's synthetic member list. |
| `conversationListProvider` | `FutureProvider.autoDispose<List<Conversation>>` | Fetches all conversations for the current user. Returns `[]` if user is not authenticated. Invalidated after send, DM creation, or group creation. |
| `groupMembersProvider` | `FutureProvider.autoDispose.family<List<GroupMember>, String>` | Fetches members of a specific group by ID. Invalidated after member mutations (bulk add, role update, remove). |

## Notes

- `conversationListProvider`/`myProfileProvider` guard on `authStateProvider.valueOrNull` — if the user logs out mid-session, they return an empty list / `null` rather than throwing.
- All `FutureProvider` instances are `.autoDispose` to avoid stale data when the consuming screen is closed.

## Dependencies

- [[../../auth/presentation/providers/auth_provider]] — `authApiClientProvider`, `authStateProvider`
- [[social_api_client]] — `SocialApiClient`
- [[../domain/models/conversation_item]] — `Conversation`
- [[../domain/models/friend]] — `Friend`
- [[../domain/models/group]] — `GroupMember`
