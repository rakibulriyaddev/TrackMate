---
title: GroupModel.cs
type: file
cs_path: TrackMate.Domain/Models/GroupModel.cs
---

# GroupModel.cs

## Purpose

Defines the group document stored in the `groupmodel` MongoDB collection. Members are embedded directly in the document rather than stored in a separate collection.

## Key Classes / Functions

- **`GroupModel : RepositoryItem`** — the group aggregate root

## `GroupModel` — MongoDB collection: `groupmodel`

| Field | Type | Description |
|-------|------|-------------|
| `GroupName` | `string?` | Display name |
| `Members` | `List<GroupMember>` | Embedded member list (not a separate collection) |
| `CreatedAt` | `DateTime` | UTC creation time |
| `CreatedBy` | `string` | UserId of the creator |

**ID**: Pre-assigned `Guid.NewGuid().ToString("N")` (no hyphens) during group creation.

## Dependencies

- [[RepositoryItem]] — base class
- [[GroupMember]] — embedded member value object (split into its own file)
- [[GroupMemberRole]] — enum for member roles (split into its own file)

## Notes

Members are stored embedded inside `GroupModel` — there is no separate members collection. Mutations (add/remove/role-change) load the full group, modify the `Members` list, and upsert the whole document.

The group's `Id` also serves as the `Conversation.Id` for group conversations — the group and its conversation share the same ID.
