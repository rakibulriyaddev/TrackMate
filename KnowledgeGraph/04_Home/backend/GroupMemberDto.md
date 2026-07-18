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
| `PhotoUrl` | `string?` | Member's profile photo URL (from Google OAuth). Populated by `SocialController.GetPhotoMapAsync`; `null` if the account has no photo. |
| `Role` | `GroupMemberRole` | `Member` / `Admin` |
| `Location` | `LocationDto?` | Last known location; null if not shared |

## Notes

Also reused (unchanged shape) by `SocialController.GetDmLocation` to return `[caller, peer]` for a DM conversation — the map tab renders that 2-entry list exactly like a group's member list. See [[../../04_Home/backend/SocialController]].
