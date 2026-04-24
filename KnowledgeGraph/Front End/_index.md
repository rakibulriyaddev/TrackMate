---
title: Front End
type: index
---

# Front End

Flutter client source — mirrors `Client/trackmate/lib/`.

## Root Files

| File | Purpose |
|------|---------|
| [[main]] | Entry point — splash, ProviderScope, LocationGate wiring |
| [[app]] | `MaterialApp.router` — wires theme + GoRouter |
| [[splash_screen]] | Animated splash with ripple effects |
| [[location_gate]] | Blocks the app until GPS permission is granted |

## Folders

- [[core/_index|core/]] — App-wide constants, router, theme, utilities
- [[features/_index|features/]] — Feature modules: `auth`, `chat`, `home`
- [[providers/_index|providers/]] — App-level Riverpod overrides
- [[shared/_index|shared/]] — Reusable widgets
