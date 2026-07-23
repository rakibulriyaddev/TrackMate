---
title: DeviceTokenController.cs
type: file
cs_path: TrackMate.Api/Controllers/DeviceTokenController.cs
---

# DeviceTokenController.cs

## Purpose

Registers and unregisters the calling user's FCM device tokens for push notifications. All endpoints are `[Authorize]` — caller identity comes from `TellMe.UserId`.

## Route

`api/device-token` (`[Route("api/device-token")]`)

## Endpoints

| Method | Route | Auth | Description |
|--------|-------|------|-------------|
| `POST` | `` | `[Authorize]` | Register (or refresh) the current user's FCM token |
| `DELETE` | `` | `[Authorize]` | Unregister the current user's FCM token |

### `POST api/device-token`
Body: `DeviceTokenRequest` (`Token`)
1. `400` if `Token` is missing/whitespace.
2. Reads `userId = TellMe.UserId`; `401` if missing.
3. Calls [[IPushNotificationService]]`.RegisterDeviceTokenAsync(userId, token)` — appends the token to `AccountModel.DeviceTokens` if not already present (deduped).
4. Returns `204 No Content`.

### `DELETE api/device-token`
Body: `DeviceTokenRequest` (`Token`)
1. Same validation as `POST`.
2. Calls [[IPushNotificationService]]`.UnregisterDeviceTokenAsync(userId, token)` — removes the token from `AccountModel.DeviceTokens`.
3. Returns `204 No Content`.

Called by the Flutter client's `push_notification_service.dart` on token refresh/first sync (`POST`), and on logout (`DELETE`) — see [[../frontend/push_notification_service|push_notification_service]].

## Dependencies

- [[IPushNotificationService]] — actual token persistence
- [[../../TrackMate.Domain/Context/TellMe]]
- [[../../TrackMate.Domain/DTOs/DeviceTokenRequest]]

## Notes

A user may register tokens from multiple devices — `AccountModel.DeviceTokens` is a `List<string>`, not a single value. Unregister only removes the one token passed in (the device that's logging out), not all of the user's tokens.
