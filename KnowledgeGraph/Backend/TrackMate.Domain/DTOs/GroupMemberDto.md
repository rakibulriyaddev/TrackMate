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
| `UserId` | `string` | Member's user ID / username |
| `Role` | `GroupMemberRole` | `Member` / `Moderator` / `Admin` |
| `Location` | `LocationDto?` | Last known location; null if not shared |
