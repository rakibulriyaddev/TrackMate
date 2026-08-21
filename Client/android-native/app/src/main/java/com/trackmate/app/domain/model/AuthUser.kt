package com.trackmate.app.domain.model

/** Mirrors the Dart client's `AuthUser` domain model. */
data class AuthUser(
    val userId: String,
    val displayName: String,
    val token: String,
    val refreshToken: String,
)
