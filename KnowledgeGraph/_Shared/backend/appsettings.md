---
title: appsettings.json
type: file
cs_path: TrackMate.Api/appsettings.json
---

# appsettings.json

## Purpose

Root configuration file for the ASP.NET Core API. Defines logging levels, allowed hosts, Google OAuth client ID, and JWT settings. Loaded automatically by the ASP.NET host builder; sensitive keys are expected to be overridden via `appsettings.Development.json` or environment variables in production.

## Key Sections

| Key | Purpose |
|-----|---------|
| `Logging:LogLevel:Default` | Default log verbosity (`Information`) |
| `AllowedHosts` | Host filtering — `*` in development |
| `Google:WebClientId` | Web OAuth 2.0 Client ID used by [[GoogleOAuthProvider]] to validate the `aud` claim of incoming Google ID tokens |
| `Jwt:Secret` | HMAC-SHA256 signing key for issued JWTs — override in production |
| `Jwt:Issuer` / `Jwt:Audience` | JWT `iss` and `aud` claims |
| `Jwt:ExpirationMinutes` | Access token lifetime (60 min) |
| `Jwt:RefreshExpirationDays` | Refresh token lifetime (30 days) |
| `Firebase:ServiceAccountKeyPath` | Filename/path of the Firebase Admin SDK service-account JSON, read by [[../../05_Conversation/backend/PushNotificationService|PushNotificationService]] to send FCM pushes. Resolved relative to `AppContext.BaseDirectory` if not rooted. |

## Notes

`Google:WebClientId` is the **Web** (type 3) OAuth 2.0 client from Google Cloud Console — not the Android client. The Android client (type 1) drives the native account picker via `google-services.json` on the Flutter side. The Web client ID is what Google sets as the `aud` claim in the ID token, and what the backend validates against.

The `Firebase:ServiceAccountKeyPath` file itself is **not committed** — it's a secret obtained manually from the Firebase console (Project Settings → Service Accounts → Generate new private key) and is gitignored (see `Api/.gitignore`). If the file is missing, [[../../05_Conversation/backend/PushNotificationService|PushNotificationService]] logs one warning and becomes a safe no-op rather than crashing the app.

## Dependencies

- [[GoogleOAuthProvider]] — reads `Google:WebClientId`
- [[TokenService]] — reads `Jwt:*` settings
- [[../../05_Conversation/backend/PushNotificationService|PushNotificationService]] — reads `Firebase:ServiceAccountKeyPath`
