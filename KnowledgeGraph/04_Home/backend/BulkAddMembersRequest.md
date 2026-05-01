---
title: BulkAddMembersRequest.cs
type: file
cs_path: TrackMate.Domain/DTOs/BulkAddMembersRequest.cs
---

# BulkAddMembersRequest.cs

## `BulkAddMembersRequest`

Request body for `POST /api/social/groups/{id}/members`.

| Property | Type | Description |
|----------|------|-------------|
| `MemberUserIds` | `List<string>` (required) | User IDs to add |
| `Role` | `GroupMemberRole` | Role to assign; defaults to `Member` (0) |

Duplicate user IDs (already in the group) are silently skipped.
