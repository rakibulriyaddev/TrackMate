package com.trackmate.app.core.util

import android.util.Base64
import org.json.JSONObject

/**
 * Minimal JWT payload-claim reader — no signature verification, this is
 * purely for reading claims already trusted because they came back from our
 * own backend over TLS. Mirrors the Dart client's `_extractClaimFromJwt`.
 */
object JwtClaims {
    fun extract(token: String, claim: String): String? {
        return try {
            val parts = token.split(".")
            if (parts.size != 3) return null
            val payloadBytes = Base64.decode(
                parts[1],
                Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP,
            )
            val json = JSONObject(String(payloadBytes, Charsets.UTF_8))
            if (json.has(claim) && !json.isNull(claim)) json.getString(claim) else null
        } catch (_: Exception) {
            null
        }
    }
}
