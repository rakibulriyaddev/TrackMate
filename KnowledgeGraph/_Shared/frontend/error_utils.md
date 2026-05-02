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

1. **DioException — String response body** → returns the string directly
2. **DioException — Map response body** → checks `data['message']`, `data['Message']`, `data['error']`, `data['Error']`
3. **HTTP status 401** → `"Session expired. Please sign in again."`
4. **HTTP status 403** → `"You don't have permission to do this."`
5. **HTTP status 404** → `"Not found."`
6. **HTTP status ≥ 500** → `"Server error. Please try again."`
7. **Timeout** (`connectionTimeout / receiveTimeout / sendTimeout`) → `"Request timed out. Check your connection."`
8. **Connection error** → `"No internet connection."`
9. **Other Dio errors** → `error.message ?? fallback`
10. **Non-Dio errors** — truncates `error.toString()` to 120 characters.

## Dependencies

- Used by [[auth_api_client]] — `setupErrorInterceptor` calls this to format SnackBar messages
- Transitively affects all screens via the global error interceptor
