package com.trackmate.app.core.network

/**
 * Marks a Retrofit endpoint to be excluded from [GlobalErrorInterceptor]'s snackbar — mirrors
 * the Dart client's per-call `Options(extra: {'silent': true})` (see `error_utils.dart`'s
 * callers), used for routine background polling/fetch calls where a transient failure shouldn't
 * interrupt the user with a message.
 */
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
annotation class SilentError
