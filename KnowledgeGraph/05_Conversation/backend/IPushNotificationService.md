---
title: IPushNotificationService.cs
type: file
cs_path: TrackMate.Application/Interfaces/IPushNotificationService.cs
---

# IPushNotificationService.cs

## Purpose

Application-layer interface for sending FCM push notifications and managing per-user device token registration. Implemented by [[PushNotificationService]] in `TrackMate.Infrastructure`, registered as a singleton in DI (see [[../../_Shared/backend/ServiceExtensions|ServiceExtensions]]).

Implementations must be a **safe no-op when Firebase isn't configured** — push is purely additive and must never break the chat send flow.

## Key Methods

| Method | Purpose |
|--------|---------|
| `RegisterDeviceTokenAsync(string userId, string token)` | Registers/refreshes a device token for the user. Dedupes. |
| `UnregisterDeviceTokenAsync(string userId, string token)` | Removes a device token, e.g. on logout. |
| `SendNewMessagePushAsync(IEnumerable<string> recipientUserIds, string conversationId, string conversationTitle, string senderName, string preview, bool isGroup)` | Sends a "new message" push to every device belonging to the given recipients (sender already excluded by the caller). `conversationId` doubles as the Android collapse key/tag so repeated messages from the same conversation update one system notification instead of stacking. |

## Dependencies

- [[PushNotificationService]] — the only implementation
- [[../../TrackMate.Domain/Models/AccountModel]] — `DeviceTokens` field, the actual storage
- [[DeviceTokenController]] — calls `RegisterDeviceTokenAsync`/`UnregisterDeviceTokenAsync`
- [[ChatController]] — calls `SendNewMessagePushAsync` after a successful `SendMessage`

## Notes

Kept as an `Application`-layer interface (not `Infrastructure`) so `ChatController`/`DeviceTokenController` in `Api` only depend on the abstraction, matching the rest of the backend's four-project layering.
