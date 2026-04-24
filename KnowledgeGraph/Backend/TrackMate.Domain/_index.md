---
title: TrackMate.Domain/
type: index
---

# TrackMate.Domain/

Core domain layer. No dependencies on infrastructure or framework code (except MongoDB attributes via models). All other projects reference this.

## Folders

| Folder | Purpose |
|--------|---------|
| [[Context/_index\|Context/]] | `RequestContext` DTO + `TellMe` ambient accessor |
| [[DTOs/_index\|DTOs/]] | Request/response DTOs used by controllers |
| [[Extensions/_index\|Extensions/]] | `ChecksumExtension` (MD5 hashing), `StringExtension` (utility) |
| [[Helpers/_index\|Helpers/]] | `AuthHelper` — deterministic auth ID generation |
| [[Models/_index\|Models/]] | MongoDB document models: accounts, messages, groups, tokens, locations |
