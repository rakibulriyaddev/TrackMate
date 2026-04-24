---
title: error_utils.dart
type: file
dart_path: lib/core/utils/error_utils.dart
---

# error_utils.dart

## Purpose

Converts raw `DioException` or generic `Object` errors into short, user-readable strings suitable for snackbars.

## Key Function

```dart
String getUserFriendlyErrorMessage(Object error, {String fallback = 'Something went wrong'})
```

### Resolution Priority

1. **DioException with response body** — checks `data['message']`, `data['Message']`, `data['error']`, `data['Error']` (case-insensitive fallback for inconsistent backend casing).
2. **HTTP status 401** → `"Invalid username or password"`
3. **HTTP status 400** → `"Invalid request. Please check your input."`
4. **Timeout** (`connectionTimeout / receiveTimeout / sendTimeout`) → `"Connection timeout. Please try again."`
5. **Connection error** → `"Could not connect. Check your internet connection."`
6. **Other Dio errors** → `error.message ?? fallback`
7. **Non-Dio errors** — truncates `error.toString()` to 100 characters.

## Dependencies

- Used by [[../../features/auth/presentation/screens/login_screen]] and [[../../features/auth/presentation/screens/register_screen]]
