package com.trackmate.app.core.network

/**
 * Thrown when the server responds 429 to a rate-limited endpoint (signin/refresh,
 * `[EnableRateLimiting("login")]` server-side, 5/min/IP) — surfaced distinctly from
 * a generic failure so the UI can show a "try again shortly" message instead of a
 * generic error.
 */
class RateLimitedException(
    message: String = "Too many attempts. Please try again in a minute.",
) : Exception(message)
