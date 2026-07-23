---
title: PushNotificationService.cs
type: file
cs_path: TrackMate.Infrastructure/Services/PushNotificationService.cs
---

# PushNotificationService.cs

## Purpose

`Infrastructure` implementation of [[IPushNotificationService]] using `FirebaseAdmin.Messaging`. Lazily initializes the Firebase Admin SDK from a service-account key file on disk — if that file is missing or invalid, the whole service becomes a **safe no-op**: it logs one warning and every register/send call is a harmless skip instead of throwing.

## Key Classes / Functions

- **`PushNotificationService : IPushNotificationService`**
- **`TryInitializeMessaging(IConfiguration, ILogger)`** (static) — reads `Firebase:ServiceAccountKeyPath` from config (see [[../../_Shared/backend/appsettings|appsettings]]). Resolves it relative to `AppContext.BaseDirectory` if not rooted. Returns `null` (logging a warning) if the key isn't configured, the file doesn't exist, or `FirebaseApp.Create` throws. Otherwise reuses `FirebaseApp.DefaultInstance` if already created (process-wide singleton) or creates it from `GoogleCredential.FromFile(fullPath)`, and returns `FirebaseMessaging.GetMessaging(app)`.
- **`EnsureEnabled()`** — returns `true` if `_messaging` is non-null; otherwise logs the "push disabled" warning **at most once per process** (`_warnedOnce`) so a chatty client doesn't spam the log, and returns `false`.
- **`RegisterDeviceTokenAsync(userId, token)`** / **`UnregisterDeviceTokenAsync(userId, token)`** — load the `AccountModel` by id, add/remove `token` from `DeviceTokens`, save if changed. No-op (not an error) if the account doesn't exist or Firebase isn't configured — these two don't call `EnsureEnabled()` since device-token bookkeeping is independent of whether pushes can actually be sent yet.
- **`SendNewMessagePushAsync(...)`** — see **Send Flow** below.

## Send Flow

1. `EnsureEnabled()` — bail if Firebase isn't configured.
2. Dedupe/clean `recipientUserIds`; bail if empty.
3. Load each recipient's `AccountModel` and collect all their `DeviceTokens` into one distinct list; bail if no tokens found (no device registered for any recipient).
4. Build `body` — `"{senderName}: {preview}"` for groups, just `preview` for DMs.
5. Build a `MulticastMessage`:
   - `Notification { Title = conversationTitle, Body = body }`
   - `Data` — `conversationId`, `type` (`"group"`/`"dm"`), `title`, `body` (read by the Flutter client's foreground handler)
   - `Android.CollapseKey = conversationId` and `Android.Notification.Tag = conversationId` — repeated pushes from the same conversation collapse into a single system notification instead of stacking (WhatsApp/Messenger-style), and `Priority = High`.
6. `_messaging.SendEachForMulticastAsync(message)`, wrapped in its own `try/catch` — a send failure only logs a warning, never throws out to the caller ([[ChatController]] already wraps its own call too, so this is defense in depth).

## Dependencies

- [[IPushNotificationService]] — interface implemented
- `FirebaseAdmin`, `FirebaseAdmin.Messaging`, `Google.Apis.Auth.OAuth2` — new NuGet package (`FirebaseAdmin`, added to `TrackMate.Infrastructure.csproj`)
- [[../../TrackMate.Application/Interfaces/IDatabaseContext]] — loads/saves `AccountModel`
- [[../../TrackMate.Domain/Models/AccountModel]] — `DeviceTokens`
- [[../../_Shared/backend/appsettings|appsettings]] — `Firebase:ServiceAccountKeyPath`

## Notes

- The service-account JSON is **not committed** — it's a secret obtained manually from the Firebase console (Project Settings → Service Accounts → Generate new private key) and is gitignored (see `Api/.gitignore`). Until it's placed at the configured path, the app runs normally with push silently disabled.
- Registered as a **singleton** in DI (see [[../../_Shared/backend/ServiceExtensions|ServiceExtensions]]), so `FirebaseApp`/`FirebaseMessaging` are created once per process, not per request.
- `RegisterDeviceTokenAsync`/`UnregisterDeviceTokenAsync` intentionally do **not** gate on `EnsureEnabled()` — token bookkeeping should keep working (and stay accurate) even before Firebase credentials are provisioned, so pushes can start flowing immediately once the key file is added later without needing every client to re-register.
