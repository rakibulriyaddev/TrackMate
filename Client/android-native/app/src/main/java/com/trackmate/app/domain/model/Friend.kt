package com.trackmate.app.domain.model

/** A friend/contact — mirrors the Dart client's `Friend` domain model 1:1. */
data class Friend(
    val id: String,
    /** Username (used for API calls and search). */
    val name: String,
    /** Full display name set during registration, if available. */
    val fullName: String? = null,
    /** URL of the user's profile photo. Null means show initials avatar. */
    val photoUrl: String? = null,
    val isOnline: Boolean = false,
) {
    /** Display name: full name if available, otherwise username. */
    val displayName: String get() = fullName?.takeIf { it.isNotEmpty() } ?: name

    val avatarInitial: String
        get() = if (name.isNotEmpty()) name[0].uppercaseChar().toString() else "?"
}
