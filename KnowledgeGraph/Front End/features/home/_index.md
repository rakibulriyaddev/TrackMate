---
title: features/home/
type: index
---

# features/home/

Handles the conversation list, user/group search, group management, and the location data layer.

## Files

| File | Layer | Purpose |
|------|-------|---------|
| [[home_routes\|home_routes]] | — | Route path constants |
| [[data/social_api_client\|data/social_api_client]] | Data | Dio HTTP client for conversations, groups, members, location |
| [[data/social_data_provider\|data/social_data_provider]] | Data | `socialApiClientProvider`, `conversationListProvider`, `groupMembersProvider` |
| [[domain/models/conversation_item\|domain/models/conversation_item]] | Domain | `Conversation` value object |
| [[domain/models/friend\|domain/models/friend]] | Domain | `Friend` value object (search results) |
| [[domain/models/group\|domain/models/group]] | Domain | `Group`, `GroupMember`, `MemberLocation`, `GroupRole` |
| [[presentation/screens/home_screen\|presentation/screens/home_screen]] | Presentation | Conversation list with All/Unread tabs, search, create group |
| [[presentation/screens/add_conversation_screen\|presentation/screens/add_conversation_screen]] | Presentation | Username search → start DM |
| [[presentation/screens/group_manage_screen\|presentation/screens/group_manage_screen]] | Presentation | Member list, role changes, bulk-add with search chips |

## Data Flow

```
HomeScreen
  └─ conversationListProvider → SocialApiClient.getConversations()
       └─ ConversationTile → push /conversation/{id} (extra: Conversation)

AddConversationScreen
  └─ client.searchUsers(q) → Friend list → client.startDm(userId)

GroupManageScreen
  └─ groupMembersProvider(groupId) → SocialApiClient.getGroupMembers()
  └─ _BulkAddCard → client.searchUsers() + client.bulkAddMembers()
```
