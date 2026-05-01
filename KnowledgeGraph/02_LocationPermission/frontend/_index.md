---
title: 02_LocationPermission/frontend/
type: index
---

# 02_LocationPermission / frontend

Single widget that wraps the app tree and enforces location permission before any other screen renders.

## Files

| Name | Purpose |
|------|---------|
| [[location_gate]] | Checks `location_when_in_use` permission; shows a blocking prompt if denied |

## State Machine
```
App start
    ↓
LocationGate checks permission
    ├─ granted → render child (GoRouter takes over)
    ├─ denied  → show "Enable Location" UI + openAppSettings() button
    └─ loading → CircularProgressIndicator
```
