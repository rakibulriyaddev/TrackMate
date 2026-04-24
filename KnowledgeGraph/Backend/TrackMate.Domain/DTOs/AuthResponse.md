---
title: AuthResponse.cs
type: file
cs_path: TrackMate.Domain/DTOs/AuthResponse.cs
---

# AuthResponse.cs

## `AuthResponse`

Returned by all three auth endpoints (register, login, refresh).

| Property | Type | Description |
|----------|------|-------------|
| `AccessToken` | `string` | Short-lived JWT (HMAC-SHA256, expiry from `Jwt:ExpirationMinutes`) |
| `RefreshToken` | `string` | Long-lived opaque token (64 random bytes, Base64 encoded) |
