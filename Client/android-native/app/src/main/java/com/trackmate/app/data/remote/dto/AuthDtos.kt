package com.trackmate.app.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Mirrors `TrackMate.Domain.DTOs.AuthResponse` — response body of both
 * `POST /api/auth/signin/oauth` and `POST /api/auth/refresh`.
 *
 * The C# class properties are PascalCase (`AccessToken`/`RefreshToken`), but
 * ASP.NET Core's default `System.Text.Json` output policy is camelCase (no
 * custom `JsonSerializerOptions`/naming policy found in `Api/`), so the
 * actual wire format is camelCase — matches the Dart client's defensive
 * `_pickString(data, ['accessToken', 'AccessToken'])` double-check, which
 * only exists because that ambiguity was never nailed down there either.
 */
@Serializable
data class AuthTokensDto(
    @SerialName("accessToken") val accessToken: String,
    @SerialName("refreshToken") val refreshToken: String,
)

/** Mirrors `TrackMate.Domain.DTOs.OAuthSignInRequest` (request binding is case-insensitive either way). */
@Serializable
data class SignInRequest(
    @SerialName("provider") val provider: String,
    @SerialName("idToken") val idToken: String,
)

/** Mirrors `TrackMate.Domain.DTOs.RefreshRequest`. */
@Serializable
data class RefreshRequest(
    @SerialName("refreshToken") val refreshToken: String,
)

/**
 * Mirrors the anonymous object returned by `AppController.Authenticate` —
 * note this endpoint is camelCase (built via `Ok(new { version, isAuthenticated, ... })`),
 * unlike the auth controller's typed PascalCase DTOs.
 */
@Serializable
data class AppAuthenticateResponseDto(
    @SerialName("version") val version: String,
    @SerialName("isAuthenticated") val isAuthenticated: Boolean,
    @SerialName("accessToken") val accessToken: String? = null,
    @SerialName("refreshToken") val refreshToken: String? = null,
)

/** Mirrors `TrackMate.Domain.DTOs.AuthenticateRequest`. */
@Serializable
data class AuthenticateRequest(
    @SerialName("refreshToken") val refreshToken: String?,
)

/** Mirrors `AppController.GetVersion`'s `{ version }` anonymous object. */
@Serializable
data class AppVersionDto(
    @SerialName("version") val version: String,
)
