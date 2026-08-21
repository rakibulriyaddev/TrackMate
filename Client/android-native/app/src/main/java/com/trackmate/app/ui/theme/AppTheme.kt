package com.trackmate.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Ported from the Dart client's `AppTheme` (core/theme/app_theme.dart), which itself is a thin
 * `ColorScheme.fromSeed` wrapper — TrackMate's real visual identity mostly lives in per-screen
 * design tokens (the `_C` classes in `map_tab.dart`, `chat_tab.dart`,
 * `add_conversation_screen.dart` — each is a screen-specific palette, not a duplicate of this one,
 * so they're intentionally left as-is rather than folded in here; see those screens' Kotlin ports
 * for the equivalent per-screen `Colors` object). What *is* shared and belongs here: the seed
 * color (`0xFF4CAF50`, also used ad hoc as the "online"/active-dot green in HomeScreen.kt and the
 * Dart `_C.onlineGreen` map-tab token) and the 12dp rounded-corner shape applied to
 * `OutlineInputBorder`/`ElevatedButton` in the Dart theme.
 */
val TrackMateOnlineGreen = Color(0xFF4CAF50)

private val TrackMatePrimary = TrackMateOnlineGreen
private val TrackMateOnPrimary = Color(0xFFFFFFFF)
private val TrackMateBackground = Color(0xFFFFFFFF)

private val LightColors = lightColorScheme(
    primary = TrackMatePrimary,
    onPrimary = TrackMateOnPrimary,
    background = TrackMateBackground,
)

private val DarkColors = darkColorScheme(
    primary = TrackMatePrimary,
    onPrimary = TrackMateOnPrimary,
)

// Mirrors the Dart theme's `_textTheme`: bold/tight-letter-spacing headline, muted body, and a
// semibold label — the rest of the scale falls back to Material3 defaults, same as Dart falling
// back to `ThemeData`'s defaults for any style it doesn't override.
private val TrackMateTypography = Typography(
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
        fontSize = 28.sp,
    ),
    bodyLarge = TextStyle(
        color = Color(0xFF424242),
        fontSize = 16.sp,
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
    ),
)

// Mirrors the Dart theme's `BorderRadius.circular(12)` applied to text fields and buttons.
private val TrackMateShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp),
)

@Composable
fun TrackMateTheme(
    useDarkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (useDarkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colorScheme,
        typography = TrackMateTypography,
        shapes = TrackMateShapes,
        content = content,
    )
}
