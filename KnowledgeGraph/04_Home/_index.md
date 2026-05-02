---
title: 04_Home/
type: index
---

# 04_Home

The main hub after login: conversation list, friend management, group creation and management, and logout. Tapping a conversation navigates to [[05_Conversation/_index|Conversation]].

`HomeScreen.initState` is the **bootstrap point for all real-time and background services** — it starts `LocationUploadService` and connects the SignalR hub. Both services remain active for the lifetime of the home session.

## Backend
[[04_Home/backend/_index|backend/]] — `SocialController`: user search, DM creation, conversation list, group CRUD, member management (with resolved display names), location upsert.

## Frontend
[[04_Home/frontend/_index|frontend/]] — `HomeScreen` (real-time bootstrap), `AddConversationScreen`, `GroupManageScreen`, `SocialApiClient`.

## Cross-links
- Conversation tap → [[05_Conversation/_index|05_Conversation]]
- Group location → [[06_Map/_index|06_Map]]
- Infrastructure: [[_Shared/_index|_Shared]]
