---
title: GroupDto.cs
type: file
cs_path: TrackMate.Domain/DTOs/GroupDto.cs
---

# GroupDto.cs

## `GroupDto`

Group response returned by group endpoints.

| Property | Type | Description |
|----------|------|-------------|
| `Id` | `string` | MongoDB group ID |
| `Name` | `string` | Group display name |
| `Members` | `List<GroupMemberDto>` | All members with roles and optional locations |
