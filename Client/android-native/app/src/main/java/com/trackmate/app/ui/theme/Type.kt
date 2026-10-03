package com.trackmate.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.trackmate.app.R

// variationSettings is still @ExperimentalTextApi in Compose 1.7.
@OptIn(ExperimentalTextApi::class)
private fun manropeWeight(weight: FontWeight) = Font(
    R.font.manrope_variable,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

/**
 * Manrope (SIL OFL, google/fonts `ofl/manrope`) — one bundled variable font in `res/font`, pinned
 * to four weights via the `wght` axis (minSdk 26, so variations apply on every device).
 */
val ManropeFamily = FontFamily(
    manropeWeight(FontWeight.Normal),
    manropeWeight(FontWeight.Medium),
    manropeWeight(FontWeight.SemiBold),
    manropeWeight(FontWeight.Bold),
)

private fun manrope(
    size: Int,
    line: Int,
    weight: FontWeight = FontWeight.Normal,
    tracking: Float = 0f,
) = TextStyle(
    fontFamily = ManropeFamily,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking.sp,
)

/**
 * Full Material3 scale on Manrope. Screens pick a role from here (never a literal `fontSize`) and
 * adjust weight/color at the call site with `.copy(...)` when a role is close but not exact.
 * Manrope sets wider than Inter, so headline tracking is only lightly tightened.
 */
val TrackMateTypography = Typography(
    displaySmall = manrope(34, 40, FontWeight.Bold, -0.4f),
    headlineLarge = manrope(30, 38, FontWeight.Bold, -0.3f),
    headlineMedium = manrope(26, 32, FontWeight.Bold, -0.25f),
    headlineSmall = manrope(22, 28, FontWeight.SemiBold, -0.15f),
    titleLarge = manrope(19, 26, FontWeight.SemiBold, -0.1f),
    titleMedium = manrope(16, 22, FontWeight.SemiBold),
    titleSmall = manrope(14, 20, FontWeight.SemiBold),
    bodyLarge = manrope(16, 24),
    bodyMedium = manrope(14, 20),
    bodySmall = manrope(12, 16),
    labelLarge = manrope(14, 20, FontWeight.SemiBold, 0.1f),
    labelMedium = manrope(12, 16, FontWeight.Medium, 0.2f),
    labelSmall = manrope(11, 14, FontWeight.Medium, 0.3f),
)
