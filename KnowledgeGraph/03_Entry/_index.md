---
title: 03_Entry/
type: index
---

# 03_Entry

Google Sign-In (OAuth-only, no password auth). A user who has never signed in (or whose token has expired and cannot be silently refreshed) lands here; accounts are created automatically on first sign-in. On success, the GoRouter redirect pushes them to [[04_Home/_index|Home]].

## Backend
[[03_Entry/backend/_index|backend/]] — OAuth sign-in + refresh endpoints, JWT + refresh token issuance.

## Frontend
[[03_Entry/frontend/_index|frontend/]] — Login screen (sole auth entry point — the separate Register screen was removed), `AuthNotifier`, `AuthRepository`.

## Cross-links
- On success → [[04_Home/_index|04_Home]]
- Infrastructure: [[_Shared/_index|_Shared]] (router redirect, api_constants, shared Dio instance)
