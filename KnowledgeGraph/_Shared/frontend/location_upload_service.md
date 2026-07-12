---
title: location_upload_service.dart
type: file
dart_path: lib/core/services/location_upload_service.dart
---

# location_upload_service.dart

## Purpose

Background service that periodically reads the device's GPS position and uploads it to the server so group members can see each other on the map. Runs a `Timer.periodic` every 30 seconds while active. Errors are silently swallowed — the next tick will retry automatically. Each tick also checks [[location_status_service|location_status_service]]'s `locationAvailableNotifier` first and skips entirely while location is off — a guaranteed-fail GPS read is not worth attempting every 30s.

## Key Class

**`LocationUploadService`**

| Member | Type | Description |
|--------|------|-------------|
| `_client` | `SocialApiClient` | Used to call `updateLocation()` |
| `_timer` | `Timer?` | Periodic upload timer; null when stopped |

| Method | Description |
|--------|-------------|
| `start()` | Starts the 30-second timer if not already running (idempotent). |
| `stop()` | Cancels the timer and nulls it. |
| `_upload()` | Returns immediately if `locationAvailableNotifier.value` is `false`. Otherwise reads `Geolocator.getCurrentPosition(accuracy: high)` then calls `_client.updateLocation(lat, lng, accuracy)`. |

## Provider

| Provider | Type | Description |
|----------|------|-------------|
| `locationUploadServiceProvider` | `Provider<LocationUploadService>` | Singleton. Sources `SocialApiClient` from `socialApiClientProvider`. Calls `service.stop()` on dispose. |

## Data Flow / Sequence

```
HomeScreen.initState
    └─ ref.read(locationUploadServiceProvider).start()

Timer.periodic(30s)
    └─ _upload()
         ↓ locationAvailableNotifier.value == false? → return (skip this tick)
         ↓ Geolocator.getCurrentPosition(high accuracy)
         ↓ SocialApiClient.updateLocation(lat, lng, accuracy)
              → PUT /api/social/location
```

## Notes

- `start()` is idempotent: calling it a second time while the timer is already running is a no-op (`if (_timer != null) return`).
- The service intentionally has no error feedback — GPS or network failures on background ticks should not surface to the user.
- Location sharing is always-on while the user is on the home screen; there is no per-group toggle in this implementation (the old `_locationTimer` in `MapTab` was removed in favour of this centralised service).
- The `locationAvailableNotifier` check was added so the timer doesn't burn a GPS/network attempt every 30s while location is known to be off — see [[location_status_service|location_status_service]] for how that notifier is kept live.

## Dependencies

- [[../../features/home/data/social_data_provider]] — `socialApiClientProvider`
- [[../../features/home/data/social_api_client]] — `SocialApiClient.updateLocation()`
- [[location_status_service]] — `locationAvailableNotifier`
