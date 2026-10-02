package com.trackmate.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.trackmate.app.R

/** Inter (SIL OFL, github.com/rsms/inter v4.1) — bundled static weights in `res/font`. */
val InterFamily = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

private fun inter(
    size: Int,
    line: Int,
    weight: FontWeight = FontWeight.Normal,
    tracking: Float = 0f,
) = TextStyle(
    fontFamily = InterFamily,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking.sp,
)

/**
 * Full Material3 scale on Inter. Screens pick a role from here (never a literal `fontSize`) and
 * adjust weight/color at the call site with `.copy(...)` when a role is close but not exact.
 */
val TrackMateTypography = Typography(
    displaySmall = inter(34, 40, FontWeight.Bold, -0.8f),
    headlineLarge = inter(30, 38, FontWeight.Bold, -0.6f),
    headlineMedium = inter(26, 32, FontWeight.Bold, -0.5f),
    headlineSmall = inter(22, 28, FontWeight.SemiBold, -0.3f),
    titleLarge = inter(19, 26, FontWeight.SemiBold, -0.2f),
    titleMedium = inter(16, 22, FontWeight.SemiBold, -0.1f),
    titleSmall = inter(14, 20, FontWeight.SemiBold),
    bodyLarge = inter(16, 24),
    bodyMedium = inter(14, 20),
    bodySmall = inter(12, 16),
    labelLarge = inter(14, 20, FontWeight.SemiBold, 0.1f),
    labelMedium = inter(12, 16, FontWeight.Medium, 0.2f),
    labelSmall = inter(11, 14, FontWeight.Medium, 0.3f),
)
