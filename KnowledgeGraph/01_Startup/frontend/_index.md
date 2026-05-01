---
title: 01_Startup/frontend/
type: index
---

# 01_Startup / frontend

Flutter app bootstrap: `main()` initializes Riverpod and hands off to the root `App` widget, which shows a splash screen while the auth state is determined.

## Files

| Name | Purpose |
|------|---------|
| [[main]] | `main()` — initializes `ProviderScope` and runs `App` |
| [[splash_screen]] | Displayed during the auth-state check before routing to Entry or Home |

## Data Flow
```
main() → ProviderScope → App → GoRouter redirect
                                    ↓
                            SplashScreen (while loading)
                                    ↓
                    authStateProvider resolves → redirect
```

## Dependencies
- [[_Shared/frontend/app_router|app_router]] — GoRouter instance that drives post-splash routing
- [[_Shared/frontend/app|app]] — Root widget
