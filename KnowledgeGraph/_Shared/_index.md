---
title: _Shared/
type: index
---

# _Shared

Cross-cutting infrastructure used by every feature. Nothing here is specific to a single user flow — it is the plumbing that all six features rely on.

## Backend
[[_Shared/backend/_index|backend/]] — DI wiring, MongoDB plumbing, ambient request context, domain utilities, SignalR registration.

## Frontend
[[_Shared/frontend/_index|frontend/]] — GoRouter, Dio shared instance, theme, shared widgets, constants, SignalR service, background location upload service.

## Conventions & History
| File | Purpose |
|------|---------|
| [[_Shared/CodingStandards\|CodingStandards]] | Observed naming/error-handling/DI conventions for backend and frontend — follow these for new code |
| [[_Shared/DecisionRecords\|DecisionRecords]] | Why past architecture/process decisions were made (OAuth-only auth, MD5 IDs, Play Store distribution, etc.) |

## New Infrastructure (this iteration)
| File | Purpose |
|------|---------|
| [[_Shared/frontend/signal_r_service\|signal_r_service]] | `HubConnection` wrapper; exposes broadcast `Stream<ChatMessage>` |
| [[_Shared/frontend/signal_r_provider\|signal_r_provider]] | Riverpod singleton + auto-connect provider tied to auth state |
| [[_Shared/frontend/location_upload_service\|location_upload_service]] | 30-s background GPS upload; centralises what was previously a per-tab timer |
| [[_Shared/Release|Release]] | App identity/signing, versioning scheme, Play Store internal testing + EC2 backend release process |

## Used by all features
- [[01_Startup/_index|01_Startup]]
- [[02_LocationPermission/_index|02_LocationPermission]]
- [[03_Entry/_index|03_Entry]]
- [[04_Home/_index|04_Home]]
- [[05_Conversation/_index|05_Conversation]]
- [[06_Map/_index|06_Map]]
