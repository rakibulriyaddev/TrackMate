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
| `baseUrl` | `http://localhost:7000` (use `10.0.2.2:7000` for Android emulator). Kestrel serves plain HTTP in dev (cleartext permitted for `localhost`/`10.0.2.2` in debug builds via `network_security_config.xml`); nginx terminates TLS in front of Kestrel in prod. |
| `oauthSignInPath` | `POST /api/auth/signin/oauth` |
| `refreshPath` | `POST /api/auth/refresh` |

Email/password paths (`registerPath`, `loginPath`) were removed when the app migrated to OAuth-only authentication.

### App (`/api/app/…`)
| Constant | Path |
|----------|------|
| `appVersionPath` | `GET /api/app/version` — see [[../../_Shared/backend/AppController\|AppController]] |
| `playStorePackageName` | `com.trackmate.app` — used to build the Play Store deep link in [[update_dialog]] |

### Social (`/api/social/…`)
| Constant | Path |
|----------|------|
| `mePath` | `GET /api/social/me` — caller's own name + photo |
| `conversationsPath` | `GET /api/social/conversations` |
| `groupsPath` | `GET/POST /api/social/groups` |
| `groupPath(id)` | `GET /api/social/groups/{id}` |
| `groupMembersPath(id)` | `GET/POST /api/social/groups/{id}/members` |
| `groupMemberPath(id, userId)` | `PUT/DELETE /api/social/groups/{id}/members/{userId}` |
| `searchUsersPath(q)` | `GET /api/social/users/search?q={encoded_q}` |
| `nearbyUsersPath` | `GET /api/social/users/nearby` — top-10 closest users by straight-line distance |
| `startDmPath` | `POST /api/social/conversations/dm` |
| `dmLocationPath(conversationId)` | `GET /api/social/conversations/{id}/location` — caller's + DM peer's live locations |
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
| `displayNameStorageKey` | User's display name (from OAuth profile) |
| `userIdStorageKey` | Current user's ID |

`usernameStorageKey` was replaced by `displayNameStorageKey` during the OAuth migration.

## Dependencies

Used by: [[auth_api_client]], [[auth_repository]], [[../../04_Home/frontend/social_api_client|social_api_client]], [[chat_api_client]], [[app_version_service]], [[update_dialog]]
