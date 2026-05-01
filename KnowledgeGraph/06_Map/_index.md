---
title: 06_Map/
type: index
---

# 06_Map

Live location sharing inside a conversation. The Map tab polls group member positions every 10 s and pushes the current user's GPS coordinates every 15 s. Rendered as the second tab inside [[05_Conversation/_index|ConversationScreen]].

## Backend
[[06_Map/backend/_index|backend/]] — `UserLocation` document, `LocationDto`, location upsert endpoint on `SocialController`.

## Frontend
[[06_Map/frontend/_index|frontend/]] — `MapTab` widget with dual polling loops.

## Cross-links
- Hosted inside: [[05_Conversation/_index|05_Conversation]] (tab 2 of `ConversationScreen`)
- Group data sourced from: [[04_Home/_index|04_Home]] (`GroupModel`, `GroupMemberDto`)
- Infrastructure: [[_Shared/_index|_Shared]]
