package com.trackmate.app.core.network

import okhttp3.Interceptor
import okhttp3.Response
import org.json.JSONException
import org.json.JSONObject
import retrofit2.Invocation
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.inject.Inject

/**
 * Shows a global error message for every non-2xx/non-401 API response, unless the endpoint is
 * marked [SilentError] — mirrors the Dart client's `AuthApiClient.setupErrorInterceptor`, the
 * single global Dio error interceptor every feature API client shares (`getUserFriendlyErrorMessage`
 * in error_utils.dart). 401s are excluded because those are [TokenAuthenticator]'s job: by the
 * time this interceptor sees a response, a successful refresh+retry has already replaced it with
 * the real outcome, so only an unrecoverable auth failure would still show 401 here.
 *
 * Registered on both the [MainClient] and [RefreshClient] OkHttpClients (see [NetworkModule]) —
 * mirrors Dart's single shared Dio instance carrying both authenticated and sign-in/refresh/
 * startup calls. Deliberately NOT on [WebSocketClient] (SignalR's raw socket isn't a request/
 * response cycle) or [OsrmClient] (map_tab.dart's routing calls use their own unshared, un-
 * intercepted Dio instance).
 */
class GlobalErrorInterceptor @Inject constructor(
    private val globalErrorBus: GlobalErrorBus,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val silent = request.tag(Invocation::class.java)
            ?.method()
            ?.isAnnotationPresent(SilentError::class.java) == true

        val response = try {
            chain.proceed(request)
        } catch (e: IOException) {
            if (!silent) globalErrorBus.emit(messageForException(e))
            throw e
        }

        if (!silent && !response.isSuccessful && response.code != 401) {
            globalErrorBus.emit(messageForResponse(response))
        }
        return response
    }

    private fun messageForResponse(response: Response): String {
        // peekBody returns a COPY without consuming the original stream — Retrofit's own
        // converter still needs to read the real body afterward to parse e.g. RateLimitedException.
        val bodyString = runCatching { response.peekBody(2048).string() }.getOrNull()
        if (!bodyString.isNullOrEmpty()) {
            if (!bodyString.trimStart().startsWith("{")) return bodyString
            extractMessageField(bodyString)?.let { return it }
        }
        return when {
            response.code == 403 -> "You don't have permission to do this."
            response.code == 404 -> "Not found."
            response.code >= 500 -> "Server error. Please try again."
            else -> "Something went wrong"
        }
    }

    private fun extractMessageField(json: String): String? = try {
        val obj = JSONObject(json)
        listOf("message", "Message", "error", "Error")
            .firstNotNullOfOrNull { key -> obj.optString(key, "").takeIf { it.isNotEmpty() } }
    } catch (_: JSONException) {
        null
    }

    private fun messageForException(e: IOException): String = when (e) {
        is SocketTimeoutException -> "Request timed out. Check your connection."
        is UnknownHostException, is ConnectException -> "No internet connection."
        else -> e.message ?: "Something went wrong"
    }
}
