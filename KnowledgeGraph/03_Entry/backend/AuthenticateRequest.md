---
title: AuthenticateRequest.cs
type: file
cs_path: TrackMate.Domain/DTOs/AuthenticateRequest.cs
---

# AuthenticateRequest.cs

## `AuthenticateRequest`

Request body for `POST /api/app/authenticate` (see [[../../_Shared/backend/AppController|AppController]]). The access token itself travels as the `Authorization: Bearer <token>` header, not in this body — only the refresh token needs a home here.

| Property | Type | Description |
|----------|------|-------------|
| `RefreshToken` | `string?` | Nullable — a never-logged-in client sends no stored refresh token at all |
