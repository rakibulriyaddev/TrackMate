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
| `baseUrl` | `String.fromEnvironment('API_BASE_URL', defaultValue: 'http://localhost')` — dev default routes through local nginx on `:80`, which reverse-proxies to Kestrel on `:5001`, mirroring the Oracle VM's nginx-in-front-of-Kestrel shape (see the `env-setup-local` skill). Cleartext permitted for `localhost`/`10.0.2.2` in debug builds via `network_security_config.xml`; use `10.0.2.2` (no port — nginx is on the default HTTP port) for Android emulator, or `10.0.2.2:5001` to bypass nginx and hit Kestrel directly. Release builds override it at compile time with `--dart-define=API_BASE_URL=https://trackmate.ttzs.live` (see [[build_gradle]] and the `build-release-apk` skill) instead of editing this file — nginx terminates TLS in front of Kestrel in prod. |
| `oauthSignInPath` | `POST /api/auth/signin/oauth` |
| `refreshPath` | `POST /api/auth/refresh` |

Email/password paths (`registerPath`, `loginPath`) were removed when the app migrated to OAuth-only authentication.

### App (`/api/app/…`)
| Constant | Path |
|----------|------|
| `appVersionPath` | `GET /api/app/version` — version only, no auth, no payload. Used **only** by the `deploy-api` skill to confirm a deploy landed; the app itself no longer calls this. See [[../../_Shared/backend/AppController\|AppController]] |
| `authenticatePath` | `POST /api/app/authenticate` — the app's cold-start auth check (validate access token, refresh if expired). Called by [[app_version_service\|app_version_service]]'s `fetchStartupInfo()`. See [[../../_Shared/backend/AppController\|AppController]] |
| `apkDownloadUrl` | `https://trackmate.ttzs.live/downloads/app-release.apk` — static file served directly by nginx (not through the dotnet app), used by [[update_dialog]] to link the update prompt straight to a downloadable APK. Replaced `playStorePackageName`/the Play Store deep link since the app isn't currently published on Play Store. |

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
