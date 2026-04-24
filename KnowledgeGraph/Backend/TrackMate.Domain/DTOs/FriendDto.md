---
title: FriendDto.cs
type: file
cs_path: TrackMate.Domain/DTOs/FriendDto.cs
---

# FriendDto.cs

## `FriendDto`

User search result returned by `GET /api/social/users/search`.

| Property | Type | Description |
|----------|------|-------------|
| `Id` | `string` | AccountModel ID (used for DM / bulk-add API calls) |
| `Name` | `string` | Username (the `AuthModel.Identifier`) |
| `FullName` | `string?` | From `AccountModel.FullName` |
| `PhotoUrl` | `string?` | From `AccountModel.PhotoUrl` |
| `IsOnline` | `bool` | Always `false` — not yet implemented |
