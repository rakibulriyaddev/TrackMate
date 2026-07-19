---
title: 04_Home/frontend/
type: index
---

# 04_Home / frontend

The post-login hub: conversation list, friend search, group management, and logout. All social API calls go through `SocialApiClient` → `social_data_provider`.

## Files

| Name | Layer | Purpose |
|------|-------|---------|
| [[home_routes]] | — | Route constants: `/home`, `/home/add`, `/home/group/:id` |
| [[social_api_client]] | Data | Dio HTTP client for all `/api/social/*` endpoints |
| [[social_data_provider]] | Data | Riverpod providers: own profile, conversations, friends, friend requests, groups |
| [[conversation_item]] | Domain | Value object: `conversationId`, `title`, `photoUrl`, `lastMessagePreview`, `unreadCount`, `isGroup`, `groupId` |
| [[friend]] | Domain | Value object: `id`, `name`, `fullName`, `photoUrl` |
| [[nearby_user]] | Domain | Value object: same shape as `friend` plus `distanceMeters`/`distanceLabel` |
| [[group]] | Domain | Value object: `id`, `name`, `members[]`, `avatarUrl` with embedded `GroupMember` (now includes `photoUrl`) |
| [[home_screen]] | Presentation | Conversation list; pull-to-refresh; logout button; navigate to Conversation or AddConversation |
| [[add_conversation_screen]] | Presentation | Search friends by username; start DM or create group |
| [[group_manage_screen]] | Presentation | Add/remove members, change roles, view group info |

## Data Flow
```
HomeScreen
    ↓ watches
conversationListProvider (social_data_provider)
    ↓ calls
SocialApiClient.getConversations()
    → GET /api/social/conversations
    → List<ConversationItem>

Tap conversation → navigate to [[05_Conversation/frontend/conversation_screen|ConversationScreen]]
Tap "+" → AddConversationScreen → startDm() or createGroup()
Long-press group → GroupManageScreen → addMembers() / updateRole()
```

## Dependencies
- [[03_Entry/frontend/auth_api_client|auth_api_client]] — shared Dio instance (inherits JWT headers + 401 refresh)
- [[_Shared/frontend/app_router|app_router]] — route definitions
