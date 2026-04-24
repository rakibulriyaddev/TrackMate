---
title: Domain/Models/
type: index
---

# Domain/Models/

MongoDB document models. All inherit `RepositoryItem` which enforces the `Id` and `GetId()` contract.

| File | Models | Description |
|------|--------|-------------|
| [[RepositoryItem\|RepositoryItem]] | `RepositoryItem` | Abstract base — `Id` field + `GetItemId()` |
| [[AccountModel\|AccountModel]] | `AccountModel`, `AuthModel`, `AuthType` | User account and authentication records |
| [[GroupModel\|GroupModel]] | `GroupModel`, `GroupMember`, `GroupMemberRole` | Group and member data |
| [[MessageModel\|MessageModel]] | `Conversation`, `UserConversation`, `MessageModel`, `MessageType` | Chat infrastructure |
| [[RefreshTokenModel\|RefreshTokenModel]] | `RefreshTokenModel` | JWT refresh tokens |
| [[UserLocation\|UserLocation]] | `UserLocation` | Last known GPS position per user |
