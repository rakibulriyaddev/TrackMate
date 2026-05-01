---
title: 01_Startup/
type: index
---

# 01_Startup

Handles the very first moments of the app lifecycle — native splash, Flutter widget tree bootstrap, and the ASP.NET Core service pipeline initialization. No user interaction occurs here; the goal is to arrive at [[02_LocationPermission/_index|Location Permission]] or the auth gate as fast as possible.

## Backend
[[01_Startup/backend/_index|backend/]] — DI registration, middleware pipeline, Scalar/OpenAPI setup.

## Frontend
[[01_Startup/frontend/_index|frontend/]] — `main()` entry point, Flutter splash screen widget.

## Cross-links
- Next: [[02_LocationPermission/_index|02_LocationPermission]]
- Infrastructure: [[_Shared/_index|_Shared]]
