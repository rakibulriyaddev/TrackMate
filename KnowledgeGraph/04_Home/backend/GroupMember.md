---
title: GroupMember.cs
type: file
cs_path: TrackMate.Domain/Models/GroupMember.cs
---

# GroupMember.cs

## Purpose

Value object embedded inside `GroupModel.Members`. Tracks which user belongs to a group and what role they hold.

## Key Classes / Functions

- **`GroupMember`** — `UserId` + `GroupMemberRole`; not a MongoDB collection, always embedded

## Notes

`Role` defaults to `GroupMemberRole.Member`. Role changes update the embedded document via a full `GroupModel` upsert — there is no partial-update path for a single member.

## Dependencies

- [[GroupModel]] — the parent document that embeds this type
- [[GroupMemberRole]] — the role enum
