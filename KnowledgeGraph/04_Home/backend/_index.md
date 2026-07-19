---
title: 04_Home/backend/
type: index
---

# 04_Home / backend

Social graph API: friend search, friend requests, direct message creation, group CRUD, member role management, and proximity-based nearby-user discovery. All endpoints are under `/api/social`.

## Files

| Name | Purpose |
|------|---------|
| [[SocialController]] | All social endpoints — own profile, friends, nearby users, DMs (+ DM location), groups, members, conversations |
| [[NearbyUserDto]] | Response: nearby user's `id`, `name`, `fullName`, `photoUrl`, `distanceMeters` |
| [[GroupModel]] | MongoDB document: group name, embedded `members[]` list |
| [[GroupMember]] | Embedded value object: `userId` + `GroupMemberRole` |
| [[GroupMemberRole]] | Enum: `Member` (0), `Admin` (2) — no Moderator |
| [[FriendDto]] | Response: friend's `id`, `name`, `fullName`, `photoUrl` |
| [[FriendRequestDto]] | Response: pending friend request details |
| [[SendFriendRequestDto]] | Request: `targetUsername` to send a friend request to |
| [[GroupDto]] | Response: group metadata + member list |
| [[GroupMemberDto]] | Embedded DTO: `userId`, `role`, `photoUrl`, last known `location`. Also reused for DM location responses. |
| [[UserConversationDto]] | Response: per-user conversation view (title, photoUrl, isGroup, unread count) |
| [[CreateGroupRequest]] | Request: `groupName`, initial `memberIds[]` |
| [[BulkAddMembersRequest]] | Request: add multiple `userIds[]` to a group |
| [[UpdateMemberRoleRequest]] | Request: change a member's role (Admin / Member) |
| [[StartDmRequest]] | Request: `targetUserId` to open a DM conversation |
| [[SendFriendRequestDto]] | Request: `targetUsername` for friend request |

## Key Design Decisions
- Conversation IDs are deterministic MD5 checksums of the sorted participant IDs — enables O(1) DM lookup without a separate index (see [[_Shared/backend/ChecksumExtension|ChecksumExtension]])
- Group IDs are deterministic MD5 of `"group:{creatorId}:{timestamp}"` at creation time
- `MessageModel` (the file) defines three MongoDB collections: `conversation`, `userconversation`, and `messagemodel` — it lives here because `SocialController` owns the conversation and userconversation lifecycle; [[05_Conversation/backend/ChatController|ChatController]] only appends messages
- Member locations are stored inside `GroupModel.Members[].Location` and updated via `PUT /api/social/groups/{id}/location`
