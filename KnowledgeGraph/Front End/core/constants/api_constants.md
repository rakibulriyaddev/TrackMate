---
title: api_constants.dart
type: file
dart_path: lib/core/constants/api_constants.dart
---

# api_constants.dart

## Purpose

Single source of truth for every URL path and secure-storage key used in the app. No other file should hard-code path strings.

## Key Class

**`ApiConstants`** — all members are `static const` or `static` methods; constructor is private (`_`).

## Endpoint Groups

### Auth (`/api/auth/…`)
| Constant | Path |
|----------|------|
| `baseUrl` | `http://localhost:7000` (use `10.0.2.2:7000` for Android emulator) |
| `registerPath` | `POST /api/auth/register/username-password` |
| `loginPath` | `POST /api/auth/login/username-password` |
| `refreshPath` | `POST /api/auth/refresh` |

### Social (`/api/social/…`)
| Constant | Path |
|----------|------|
| `conversationsPath` | `GET /api/social/conversations` |
| `groupsPath` | `GET/POST /api/social/groups` |
| `groupPath(id)` | `GET /api/social/groups/{id}` |
| `groupMembersPath(id)` | `GET/POST /api/social/groups/{id}/members` |
| `groupMemberPath(id, userId)` | `PUT/DELETE /api/social/groups/{id}/members/{userId}` |
| `searchUsersPath(q)` | `GET /api/social/users/search?q={encoded_q}` |
| `startDmPath` | `POST /api/social/conversations/dm` |
| `updateLocationPath` | `PUT /api/social/location` |

### Chat (`/api/chat/…`)
| Constant | Path |
|----------|------|
| `messagesPath(conversationId)` | `GET/POST /api/chat/{id}/messages` |
| `markAsReadPath(conversationId)` | `PUT /api/chat/{id}/read` |

### Storage Keys
| Key | Stored Value |
|-----|-------------|
| `tokenStorageKey` | JWT access token |
| `refreshTokenStorageKey` | Refresh token |
| `usernameStorageKey` | Current user's username |
| `userIdStorageKey` | Current user's ID |

## Dependencies

Used by: [[../../../features/auth/data/auth_api_client]], [[../../../features/auth/data/auth_repository]], [[../../../features/home/data/social_api_client]], [[../../../features/chat/data/chat_api_client]]
