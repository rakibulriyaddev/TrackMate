package com.trackmate.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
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
 * design tokens (the `_C`/`_AppColors` classes in `map_tab.dart`, `chat_tab.dart`,
 * `add_conversation_screen.dart`, `home_screen.dart`, `group_manage_screen.dart` — each is a
 * screen-specific palette, not a duplicate of this one, so they're intentionally left as-is
 * rather than folded in here; see those screens' Kotlin ports for the equivalent per-screen
 * `Colors` object). What *is* shared and belongs here: the seed color (`0xFF4CAF50`, also used ad
 * hoc as the "online"/active-dot green in HomeScreen.kt and the Dart `_C.onlineGreen` map-tab
 * token) and the 12dp rounded-corner shape applied to `OutlineInputBorder`/`ElevatedButton` in the
 * Dart theme.
 *
 * IMPORTANT — light-only, always: `app.dart`'s `MaterialApp.router` sets only `theme:
 * AppTheme.lightTheme` with no `darkTheme`/`themeMode`, so the Dart client never follows the
 * system dark-mode setting — it is always light. This theme previously exposed a `useDarkTheme:
 * Boolean = isSystemInDarkTheme()` toggle with a real `darkColorScheme()`, which meant any screen
 * that didn't hardcode its own colors (HomeScreen, AddConversationScreen, GroupManageScreen,
 * SplashScreen) would render near-black under system dark mode while screens with hardcoded
 * light palettes (ChatTab, MapTab) stayed light — exactly the dark/light split seen on-device.
 * There is intentionally no dark theme here anymore.
 */
val TrackMateOnlineGreen = Color(0xFF4CAF50)

private val TrackMatePrimary = TrackMateOnlineGreen
private val TrackMateOnPrimary = Color(0xFFFFFFFF)

// Approximates Flutter's `ColorScheme.fromSeed(seedColor: 0xFF4CAF50, brightness: light)` —
// Material3's HCT seed-generation algorithm isn't available in Compose Material3 without the
// separate material-color-utilities library, so these are hand-picked light-tonal-palette values
// for a green seed rather than an algorithmically identical match. They matter far less than the
// per-screen palettes above, since almost every screen overrides background/surface explicitly;
// this only shows through on the handful of stock Material3 widgets (dialogs, snackbars, default
// FAB/CircularProgressIndicator tinting) that fall back to theme defaults. Every ColorScheme role
// is set below (not just the handful a screen might touch) so nothing silently falls back to
// Compose's stock Material-purple baseline.
private val LightColors = lightColorScheme(
    primary = TrackMatePrimary,
    onPrimary = TrackMateOnPrimary,
    primaryContainer = Color(0xFFC8E6C9),
    onPrimaryContainer = Color(0xFF1B5E20),
    secondary = Color(0xFF52634F),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD5E8D2),
    onSecondaryContainer = Color(0xFF101F0F),
    tertiary = Color(0xFF3A5998),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD9E2FF),
    onTertiaryContainer = Color(0xFF001A41),
    background = Color(0xFFFCFDF6),
    onBackground = Color(0xFF1A1C18),
    surface = Color(0xFFFCFDF6),
    onSurface = Color(0xFF1A1C18),
    surfaceVariant = Color(0xFFDDE5D9),
    onSurfaceVariant = Color(0xFF43483E),
    surfaceTint = TrackMatePrimary,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F8EF),
    surfaceContainer = Color(0xFFF0F2E9),
    surfaceContainerHigh = Color(0xFFEAECE4),
    surfaceContainerHighest = Color(0xFFE5E7DE),
    surfaceBright = Color(0xFFFCFDF6),
    surfaceDim = Color(0xFFDBDCD5),
    outline = Color(0xFF73796C),
    outlineVariant = Color(0xFFC3C8BC),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFF2F312C),
    inverseOnSurface = Color(0xFFF1F1EA),
    inversePrimary = Color(0xFF8DD787),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

// Mirrors the Dart theme's `_textTheme`: bold/tight-letter-spacing headline, muted body, and a
// semibold label — the rest of the scale falls back to Material3 defaults, same as Dart falling
// back to `ThemeData`'s defaults for any style it doesn't override.
private val TrackMateTypography = Typography(
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
        fontSize = 28.sp,
        lineHeight = 36.sp,
    ),
    bodyLarge = TextStyle(
        color = Color(0xFF424242),
        fontSize = 16.sp,
        letterSpacing = 0.5.sp,
        lineHeight = 24.sp,
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        letterSpacing = 0.1.sp,
        lineHeight = 20.sp,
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

/**
 * Compose's default `Button`/`OutlinedTextField` don't read [Shapes] for their container shape
 * (M3's filled-button shape token is fixed to "full"/stadium, independent of the app's shape
 * scale) — so unlike Flutter's `ElevatedButtonTheme`/`InputDecorationTheme`, there's no single
 * theme-level knob that makes every default button/field 12dp-rounded. Call sites pass this
 * explicitly instead.
 */
val AppComponentShape = RoundedCornerShape(12.dp)

@Composable
fun TrackMateTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = LightColors,
        typography = TrackMateTypography,
        shapes = TrackMateShapes,
        content = content,
    )
}
