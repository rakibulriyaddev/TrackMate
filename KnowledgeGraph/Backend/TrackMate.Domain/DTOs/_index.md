---
title: Domain/DTOs/
type: index
---

# Domain/DTOs/

Request and response data transfer objects. No business logic — plain properties only.

## Auth DTOs

| File | Purpose |
|------|---------|
| [[RegisterModel\|RegisterModel]] | Registration request (`FullName`, `Username`, `Password`) |
| [[LoginModel\|LoginModel]] | Login request (`Username`, `Password`) |
| [[RefreshRequest\|RefreshRequest]] | Token refresh request (`RefreshToken`) |
| [[AuthResponse\|AuthResponse]] | Token pair response (`AccessToken`, `RefreshToken`) |

## Message DTOs

| File | Purpose |
|------|---------|
| [[MessageDto\|MessageDto]] | Single message response (`Id`, `ConversationId`, `SenderId`, `Order`, `Text`, `SentAt`) |
| [[SendMessageRequest\|SendMessageRequest]] | Send message body (`Text`) |
| [[UserConversationDto\|UserConversationDto]] | Conversation list item (title, unread count, preview, flags) |

## Group DTOs

| File | Purpose |
|------|---------|
| [[GroupDto\|GroupDto]] | Group response (`Id`, `Name`, `Members`) |
| [[GroupMemberDto\|GroupMemberDto]] | Member with role and optional location |
| [[CreateGroupRequest\|CreateGroupRequest]] | Create group body (`Name`, optional `MemberUserIds`) |
| [[BulkAddMembersRequest\|BulkAddMembersRequest]] | Bulk-add body (`MemberUserIds`, `Role`) |
| [[UpdateMemberRoleRequest\|UpdateMemberRoleRequest]] | Role change body (`Role`) |

## Social DTOs

| File | Purpose |
|------|---------|
| [[FriendDto\|FriendDto]] | User search result (`Id`, `Name`, `FullName`, `PhotoUrl`, `IsOnline`) |
| [[FriendRequestDto\|FriendRequestDto]] | Friend request record (not yet used by API) |
| [[SendFriendRequestDto\|SendFriendRequestDto]] | Friend request body (not yet used by API) |
| [[StartDmRequest\|StartDmRequest]] | Start DM body (`TargetUserId`) |
| [[LocationDto\|LocationDto]] | Location coordinates + `UpdateLocationRequest` |
