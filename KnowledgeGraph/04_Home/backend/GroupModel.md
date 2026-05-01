---
title: GroupModel.cs
type: file
cs_path: TrackMate.Domain/Models/GroupModel.cs
---

# GroupModel.cs

## Purpose

Defines the group document and its embedded member list.

## `GroupMemberRole` Enum

```csharp
enum GroupMemberRole { Member, Moderator, Admin }
```

Integer indices: 0 = Member, 1 = Moderator, 2 = Admin. Sent as an integer in API requests (`BulkAddMembersRequest.Role`).

## `GroupMember` — Embedded document (not a collection)

| Field | Type | Description |
|-------|------|-------------|
| `UserId` | `string` | The member's account ID / username |
| `Role` | `GroupMemberRole` | Their role; defaults to `Member` |

## `GroupModel` — MongoDB collection: `groupmodel`

| Field | Type | Description |
|-------|------|-------------|
| `GroupName` | `string?` | Display name |
| `Members` | `List<GroupMember>` | Embedded member list (not a separate collection) |
| `CreatedAt` | `DateTime` | UTC creation time |
| `CreatedBy` | `string` | UserId of the creator |

**ID**: Pre-assigned `Guid.NewGuid().ToString("N")` (no hyphens) during group creation.

## Notes

Members are stored embedded inside `GroupModel` — there is no separate members collection. Mutations (add/remove/role-change) load the full group, modify the `Members` list, and upsert the whole document.

The group's `Id` also serves as the `Conversation.Id` for group conversations (the group and its conversation share the same ID).
