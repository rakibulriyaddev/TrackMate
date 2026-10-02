package com.trackmate.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.trackmate.app.ui.theme.TmSize
import com.trackmate.app.ui.theme.TmSpacing
import com.trackmate.app.ui.theme.TrackMateTheme

/**
 * Primary call-to-action: brand gradient (or solid danger when [destructive]), soft brand shadow,
 * ripple, disabled/loading states. Width is up to the caller (`fillMaxWidth()` / `weight`).
 */
@Composable
fun TmPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    destructive: Boolean = false,
    leadingIcon: ImageVector? = null,
) {
    val colors = TrackMateTheme.colors
    val shape = MaterialTheme.shapes.medium
    val active = enabled && !loading
    val fill = when {
        !enabled -> SolidColor(colors.surface2)
        destructive -> SolidColor(colors.danger)
        else -> colors.primaryGradient
    }
    val content = when {
        !enabled -> colors.textMuted
        destructive -> colors.surface
        else -> colors.onPrimary
    }
    Box(
        modifier = modifier
            .height(TmSize.button)
            .then(
                if (enabled) {
                    Modifier.shadow(
                        elevation = 10.dp,
                        shape = shape,
                        ambientColor = (if (destructive) colors.danger else colors.primary).copy(alpha = 0.35f),
                        spotColor = (if (destructive) colors.danger else colors.primary).copy(alpha = 0.35f),
                    )
                } else {
                    Modifier
                },
            )
            .clip(shape)
            .background(fill)
            .clickable(enabled = active, role = Role.Button, onClick = onClick)
            .padding(horizontal = TmSpacing.xl),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(color = content, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.alpha(if (loading) 0f else 1f),
        ) {
            if (leadingIcon != null) {
                Icon(leadingIcon, contentDescription = null, tint = content, modifier = Modifier.size(TmSize.iconSm))
                Spacer(Modifier.width(TmSpacing.sm))
            }
            Text(text, style = MaterialTheme.typography.labelLarge, color = content)
        }
    }
}

/** Outlined secondary action, same height/shape as [TmPrimaryButton]. */
@Composable
fun TmSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
) {
    val colors = TrackMateTheme.colors
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.defaultMinSize(minHeight = TmSize.button),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(TmSize.hairline, colors.border),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.textPrimary),
        contentPadding = PaddingValues(horizontal = TmSpacing.xl),
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(TmSize.iconSm))
            Spacer(Modifier.width(TmSpacing.sm))
        }
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

/** Low-emphasis inline action (brand-colored text). */
@Composable
fun TmTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    destructive: Boolean = false,
) {
    val colors = TrackMateTheme.colors
    TextButton(
        onClick = onClick,
        modifier = modifier,
        colors = ButtonDefaults.textButtonColors(contentColor = if (destructive) colors.danger else colors.primary),
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

/** Brand-gradient floating action button. */
@Composable
fun TmGradientFab(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrackMateTheme.colors
    val shape = MaterialTheme.shapes.large
    Box(
        modifier = modifier
            .size(58.dp)
            .shadow(14.dp, shape, ambientColor = colors.primary.copy(alpha = 0.4f), spotColor = colors.primary.copy(alpha = 0.4f))
            .clip(shape)
            .background(colors.primaryGradient)
            .clickable(role = Role.Button, onClickLabel = contentDescription, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = colors.onPrimary, modifier = Modifier.size(TmSize.iconLg))
    }
}

/** Small round icon button on a soft tonal fill — map controls, inline toolbars. */
@Composable
fun TmTonalIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
) {
    val colors = TrackMateTheme.colors
    Box(
        modifier = modifier
            .size(TmSize.minTouch)
            .shadow(6.dp, MaterialTheme.shapes.medium, ambientColor = colors.shadow, spotColor = colors.shadow)
            .clip(MaterialTheme.shapes.medium)
            .background(if (selected) colors.primary else colors.surface)
            .clickable(role = Role.Button, onClickLabel = contentDescription, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = if (selected) colors.onPrimary else colors.textPrimary,
            modifier = Modifier.size(TmSize.iconMd),
        )
    }
}
