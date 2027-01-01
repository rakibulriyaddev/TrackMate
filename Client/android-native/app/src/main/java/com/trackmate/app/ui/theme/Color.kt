package com.trackmate.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * TrackMate's semantic color tokens — the single source of every color a screen draws. Screens
 * read these via `TrackMateTheme.colors` and never declare their own hex values; stock Material3
 * widgets get the same palette through [toColorScheme], so dialogs/snackbars/sheets match too.
 *
 * The brand is the navy/indigo family (`primary` 0xFF2C4A8F) that Home, Groups, Add Conversation,
 * Profile and Login already used — it replaces the old per-screen olive (Chat) and cyan (Splash)
 * palettes. Chat content (own bubbles, composer, reply accents) uses its own teal→green
 * `chatAccent` family instead; the conversation top bar and map stay on the navy brand.
 */
@Immutable
data class TrackMateColors(
    val isDark: Boolean,
    // Surfaces
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val border: Color,
    val scrim: Color,
    // Brand
    val primary: Color,
    val primaryDeep: Color,
    val onPrimary: Color,
    val primarySoft: Color,
    val onPrimarySoft: Color,
    // Text
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    // Status
    val danger: Color,
    val dangerSoft: Color,
    val online: Color,
    val offline: Color,
    val seenTick: Color,
    /** [seenTick]'s role on the user's own bubble, whose gradient swallows that blue. */
    val seenOnBubbleMine: Color,
    val warning: Color,
    // Chat (teal/green accent — chat content only; chrome and map stay navy)
    val chatAccent: Color,
    val onChatAccent: Color,
    val chatAccentSoft: Color,
    val bubbleMineStart: Color,
    val bubbleMineEnd: Color,
    val onBubbleMine: Color,
    val bubbleTheirs: Color,
    val onBubbleTheirs: Color,
    val shadow: Color,
    // Splash / login hero (always dark navy, both themes)
    val splashBg: Color,
    val splashBgDeep: Color,
    val splashGlow: Color,
    val splashGlowDeep: Color,
    // Deterministic avatar fallback fills (see [avatarColorFor]) + the initial drawn on them
    val avatarPalette: List<Color>,
    val onAvatar: Color,
) {
    val primaryGradient: Brush get() = Brush.linearGradient(listOf(primary, primaryDeep))
    val chatAccentGradient: Brush get() = Brush.linearGradient(listOf(bubbleMineStart, bubbleMineEnd))
    val bubbleMineGradient: Brush get() = Brush.linearGradient(listOf(bubbleMineStart, bubbleMineEnd))

    /** Stable fill for an initials avatar — sum of the key's char codes, mod palette size. */
    fun avatarColorFor(key: String): Color =
        avatarPalette[key.sumOf { it.code } % avatarPalette.size]
}

private val SharedAvatarPalette = listOf(
    Color(0xFF7B8CDE), Color(0xFFA78BFA), Color(0xFF34D1BF),
    Color(0xFFFFBF47), Color(0xFFFF8FAB), Color(0xFF5BE3A4),
)

val LightTrackMateColors = TrackMateColors(
    isDark = false,
    bg = Color(0xFFF0F2F5),
    surface = Color(0xFFFFFFFF),
    surface2 = Color(0xFFE8ECF2),
    border = Color(0xFFD4DAE6),
    scrim = Color(0x99000000),
    primary = Color(0xFF2C4A8F),
    primaryDeep = Color(0xFF1A306B),
    onPrimary = Color(0xFFFFFFFF),
    primarySoft = Color(0xFFDDE4F5),
    onPrimarySoft = Color(0xFF1A306B),
    textPrimary = Color(0xFF0F1F3D),
    textSecondary = Color(0xFF5A6A85),
    // Darker than the old 0xFFAAB4C8 so muted text still clears 4.5:1 on white.
    textMuted = Color(0xFF7D8AA3),
    danger = Color(0xFFC0392B),
    dangerSoft = Color(0xFFFCE8E8),
    online = Color(0xFF4CAF50),
    offline = Color(0xFFBDBDBD),
    seenTick = Color(0xFF3897F0),
    seenOnBubbleMine = Color(0xFF9BD8FF),
    warning = Color(0xFFE6A23C),
    chatAccent = Color(0xFF0B7A70),
    onChatAccent = Color(0xFFFFFFFF),
    chatAccentSoft = Color(0xFFD5F2EE),
    // Both stops clear 4.5:1 against white text.
    bubbleMineStart = Color(0xFF0B7A70),
    bubbleMineEnd = Color(0xFF2E7D32),
    onBubbleMine = Color(0xFFFFFFFF),
    bubbleTheirs = Color(0xFFFFFFFF),
    onBubbleTheirs = Color(0xFF0F1F3D),
    shadow = Color(0x140F1F3D),
    splashBg = Color(0xFF0A1628),
    splashBgDeep = Color(0xFF0D2137),
    splashGlow = Color(0xFF7FA2F0),
    splashGlowDeep = Color(0xFF3A5BA8),
    avatarPalette = SharedAvatarPalette,
    onAvatar = Color(0xFF14213D),
)

val DarkTrackMateColors = TrackMateColors(
    isDark = true,
    bg = Color(0xFF0B1220),
    surface = Color(0xFF121A2B),
    surface2 = Color(0xFF1A2438),
    border = Color(0xFF26324A),
    scrim = Color(0xB3000000),
    primary = Color(0xFF8FA8E8),
    primaryDeep = Color(0xFF6584D4),
    onPrimary = Color(0xFF0B1A3F),
    primarySoft = Color(0xFF223258),
    onPrimarySoft = Color(0xFFC9D5F5),
    textPrimary = Color(0xFFE6EBF5),
    textSecondary = Color(0xFFA3AEC4),
    textMuted = Color(0xFF7A87A1),
    danger = Color(0xFFEF6B5B),
    dangerSoft = Color(0xFF3A1E22),
    online = Color(0xFF5BD06A),
    offline = Color(0xFF5D6780),
    seenTick = Color(0xFF6CB4FF),
    seenOnBubbleMine = Color(0xFF9BD8FF),
    warning = Color(0xFFF0B85A),
    chatAccent = Color(0xFF4FD1BE),
    onChatAccent = Color(0xFF04201C),
    chatAccentSoft = Color(0xFF123A36),
    bubbleMineStart = Color(0xFF0B6E65),
    bubbleMineEnd = Color(0xFF256B2A),
    onBubbleMine = Color(0xFFFFFFFF),
    bubbleTheirs = Color(0xFF1A2438),
    onBubbleTheirs = Color(0xFFE6EBF5),
    shadow = Color(0x33000000),
    splashBg = Color(0xFF0A1628),
    splashBgDeep = Color(0xFF0D2137),
    splashGlow = Color(0xFF7FA2F0),
    splashGlowDeep = Color(0xFF3A5BA8),
    avatarPalette = SharedAvatarPalette,
    onAvatar = Color(0xFF14213D),
)

/** Builds the Material3 scheme from the tokens so stock widgets never fall back to M3 purple. */
fun TrackMateColors.toColorScheme(): ColorScheme =
    if (isDark) {
        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primarySoft,
            onPrimaryContainer = onPrimarySoft,
            secondary = textSecondary,
            onSecondary = bg,
            secondaryContainer = surface2,
            onSecondaryContainer = textPrimary,
            tertiary = seenTick,
            onTertiary = bg,
            background = bg,
            onBackground = textPrimary,
            surface = surface,
            onSurface = textPrimary,
            surfaceVariant = surface2,
            onSurfaceVariant = textSecondary,
            surfaceTint = primary,
            surfaceContainerLowest = bg,
            surfaceContainerLow = surface,
            surfaceContainer = surface,
            surfaceContainerHigh = surface2,
            surfaceContainerHighest = surface2,
            surfaceBright = surface2,
            surfaceDim = bg,
            outline = textMuted,
            outlineVariant = border,
            scrim = Color.Black,
            inverseSurface = textPrimary,
            inverseOnSurface = bg,
            inversePrimary = LightTrackMateColors.primary,
            error = danger,
            onError = bg,
            errorContainer = dangerSoft,
            onErrorContainer = danger,
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primarySoft,
            onPrimaryContainer = onPrimarySoft,
            secondary = textSecondary,
            onSecondary = surface,
            secondaryContainer = surface2,
            onSecondaryContainer = textPrimary,
            tertiary = seenTick,
            onTertiary = surface,
            background = bg,
            onBackground = textPrimary,
            surface = surface,
            onSurface = textPrimary,
            surfaceVariant = surface2,
            onSurfaceVariant = textSecondary,
            surfaceTint = primary,
            surfaceContainerLowest = surface,
            surfaceContainerLow = surface,
            surfaceContainer = surface,
            surfaceContainerHigh = surface,
            surfaceContainerHighest = surface2,
            surfaceBright = surface,
            surfaceDim = surface2,
            outline = textMuted,
            outlineVariant = border,
            scrim = Color.Black,
            inverseSurface = Color(0xFF111111),
            inverseOnSurface = Color.White,
            inversePrimary = DarkTrackMateColors.primary,
            error = danger,
            onError = surface,
            errorContainer = dangerSoft,
            onErrorContainer = danger,
        )
    }
