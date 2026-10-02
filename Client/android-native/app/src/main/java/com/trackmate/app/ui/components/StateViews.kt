package com.trackmate.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.trackmate.app.R
import com.trackmate.app.ui.theme.TmSpacing
import com.trackmate.app.ui.theme.TrackMateTheme

/** Full-area centered spinner. */
@Composable
fun TmLoading(modifier: Modifier = Modifier) {
    val label = stringResource(R.string.state_loading)
    Box(modifier = modifier.fillMaxSize().semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = TrackMateTheme.colors.primary, strokeWidth = 2.5.dp, modifier = Modifier.size(32.dp))
    }
}

/** Full-area error with an icon, message, and Retry. */
@Composable
fun TmError(
    onRetry: (() -> Unit)?,
    modifier: Modifier = Modifier,
    message: String = stringResource(R.string.state_failed_to_load),
    icon: ImageVector = Icons.Outlined.CloudOff,
) {
    TmMessageState(
        icon = icon,
        title = null,
        body = message,
        actionLabel = onRetry?.let { stringResource(R.string.action_retry) },
        onAction = onRetry,
        iconTint = TrackMateTheme.colors.danger,
        modifier = modifier,
    )
}

/** Full-area empty state with optional call to action. */
@Composable
fun TmEmpty(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    body: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    TmMessageState(
        icon = icon,
        title = title,
        body = body,
        actionLabel = actionLabel,
        onAction = onAction,
        iconTint = TrackMateTheme.colors.primary,
        modifier = modifier,
    )
}

@Composable
private fun TmMessageState(
    icon: ImageVector,
    title: String?,
    body: String?,
    actionLabel: String?,
    onAction: (() -> Unit)?,
    iconTint: androidx.compose.ui.graphics.Color,
    modifier: Modifier,
) {
    val colors = TrackMateTheme.colors
    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = TmSpacing.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier.size(72.dp).clip(CircleShape).background(iconTint.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(32.dp))
        }
        Spacer(Modifier.height(TmSpacing.lg))
        if (title != null) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(TmSpacing.xs))
        }
        if (body != null) {
            Text(
                body,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
            )
        }
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(TmSpacing.xl))
            TmPrimaryButton(text = actionLabel, onClick = onAction)
        }
    }
}
