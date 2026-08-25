package com.trackmate.app.core.network

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Global "an API call failed" event stream — mirrors the Dart client's single shared Dio error
 * interceptor, which shows a SnackBar for any non-2xx/non-401 response app-wide regardless of
 * whether the screen that triggered it does its own local error handling too. [emit] is called
 * from [GlobalErrorInterceptor] on an OkHttp background thread, hence the non-suspending
 * [MutableSharedFlow.tryEmit] rather than a suspend `emit`.
 */
@Singleton
class GlobalErrorBus @Inject constructor() {
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    fun emit(message: String) {
        _messages.tryEmit(message)
    }
}
