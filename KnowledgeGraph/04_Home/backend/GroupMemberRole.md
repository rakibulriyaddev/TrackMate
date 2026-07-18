---
title: GroupMemberRole.cs
type: file
cs_path: TrackMate.Domain/Models/Enums/GroupMemberRole.cs
---

# GroupMemberRole.cs

## Purpose

Enum defining the permission level of a group member. Stored as an integer index in the embedded `GroupMember` document.

## Key Classes / Functions

- **`GroupMemberRole`** — `Member = 0`, `Admin = 2`. Only two roles exist; `Moderator` (formerly `1`) was removed. `Admin` keeps its original numeric value explicitly (rather than renumbering to `1`) so any group already persisted with `Role: 2` in MongoDB still deserializes correctly — no migration needed, the gap at `1` is just unused.

## Notes

Sent as an integer in API requests (`UpdateMemberRoleRequest.Role`, `BulkAddMembersRequest.Role`). `SocialController` enforces `Admin`-only for role changes and member removal (see [[SocialController]] — `IsAdmin` helper), and bulk-add always forces `Member` server-side regardless of what the request sends.

## Dependencies

- [[GroupMember]] — embeds this enum as the `Role` field
- [[UpdateMemberRoleRequest]] — carries this value over the wire
