---
title: 05_Conversation/
type: index
---

# 05_Conversation

Real-time(ish) chat for direct and group conversations. `ConversationScreen` is a tab container hosting a **Chat tab** (messages + polling) and a **Map tab** (live locations). The Map tab is documented separately in [[06_Map/_index|06_Map]].

## Backend
[[05_Conversation/backend/_index|backend/]] — `ChatController`: send message, fetch messages, mark read.

## Frontend
[[05_Conversation/frontend/_index|frontend/]] — `ConversationScreen`, `ChatTab`, message provider, message model.

## Cross-links
- Map tab lives in: [[06_Map/_index|06_Map]]
- Entry point from: [[04_Home/_index|04_Home]] (conversation list tap)
- Infrastructure: [[_Shared/_index|_Shared]]
