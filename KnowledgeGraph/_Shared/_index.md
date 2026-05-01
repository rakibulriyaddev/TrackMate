---
title: _Shared/
type: index
---

# _Shared

Cross-cutting infrastructure used by every feature. Nothing here is specific to a single user flow — it is the plumbing that all six features rely on.

## Backend
[[_Shared/backend/_index|backend/]] — DI wiring, MongoDB plumbing, ambient request context, domain utilities.

## Frontend
[[_Shared/frontend/_index|frontend/]] — GoRouter, Dio shared instance, theme, shared widgets, constants.

## Used by all features
- [[01_Startup/_index|01_Startup]]
- [[02_LocationPermission/_index|02_LocationPermission]]
- [[03_Entry/_index|03_Entry]]
- [[04_Home/_index|04_Home]]
- [[05_Conversation/_index|05_Conversation]]
- [[06_Map/_index|06_Map]]
