package com.trackmate.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * TrackMate's theme: semantic color tokens ([TrackMateColors], light + dark), the Manrope type
 * scale ([TrackMateTypography]), shapes ([TrackMateShapes]/[TmShapes]) and spacing ([TmSpacing]).
 *
 * Dark mode follows the system. It was previously disabled because every screen hardcoded its
 * own light palette, so only the few stock-themed widgets flipped dark — a half-dark/half-light
 * app. Now every screen reads [TrackMateTheme.colors] instead of private hex values, so both
 * themes render consistently.
 */
private val LocalTrackMateColors = staticCompositionLocalOf { LightTrackMateColors }

@Composable
fun TrackMateTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkTrackMateColors else LightTrackMateColors
    CompositionLocalProvider(LocalTrackMateColors provides colors) {
        MaterialTheme(
            colorScheme = colors.toColorScheme(),
            typography = TrackMateTypography,
            shapes = TrackMateShapes,
            content = content,
        )
    }
}

object TrackMateTheme {
    val colors: TrackMateColors
        @Composable @ReadOnlyComposable
        get() = LocalTrackMateColors.current
}
