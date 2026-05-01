---
title: GroupMemberRole.cs
type: file
cs_path: TrackMate.Domain/Models/Enums/GroupMemberRole.cs
---

# GroupMemberRole.cs

## Purpose

Enum defining the permission level of a group member. Stored as an integer index in the embedded `GroupMember` document.

## Key Classes / Functions

- **`GroupMemberRole`** — `Member` (0), `Moderator` (1), `Admin` (2)

## Notes

Sent as an integer in API requests (`UpdateMemberRoleRequest.Role`). Only `Admin` is currently checked for permission gates (e.g. adding/removing members, changing roles). `Moderator` is defined but not yet enforced.

## Dependencies

- [[GroupMember]] — embeds this enum as the `Role` field
- [[UpdateMemberRoleRequest]] — carries this value over the wire
