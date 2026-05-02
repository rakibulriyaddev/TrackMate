---
title: GroupMemberDto.cs
type: file
cs_path: TrackMate.Domain/DTOs/GroupMemberDto.cs
---

# GroupMemberDto.cs

## `GroupMemberDto`

A single group member as returned in group responses.

| Property | Type | Description |
|----------|------|-------------|
| `UserId` | `string` (required) | Member's user ID |
| `Name` | `string?` | Resolved display name — `AccountModel.FullName` if set, otherwise `AuthModel.Identifier` (username). Populated by `SocialController.GetNameMapAsync`. |
| `Role` | `GroupMemberRole` | `Member` / `Moderator` / `Admin` |
| `Location` | `LocationDto?` | Last known location; null if not shared |
