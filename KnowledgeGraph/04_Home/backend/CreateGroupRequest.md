---
title: CreateGroupRequest.cs
type: file
cs_path: TrackMate.Domain/DTOs/CreateGroupRequest.cs
---

# CreateGroupRequest.cs

## `CreateGroupRequest`

Request body for `POST /api/social/groups`.

| Property | Type | Description |
|----------|------|-------------|
| `Name` | `string` (required) | Group display name |
| `MemberUserIds` | `List<string>?` | Optional initial members (caller is always added as Admin) |
