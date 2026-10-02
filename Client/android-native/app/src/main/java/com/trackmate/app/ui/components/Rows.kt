package com.trackmate.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.trackmate.app.ui.theme.TmSize
import com.trackmate.app.ui.theme.TmSpacing
import com.trackmate.app.ui.theme.TrackMateTheme

/**
 * Standard list row: leading slot (avatar/icon tile), title + optional subtitle, trailing slot,
 * optional inset divider aligned with the text column.
 */
@Composable
fun TmListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    emphasized: Boolean = false,
    titleColor: Color = TrackMateTheme.colors.textPrimary,
    subtitleColor: Color = TrackMateTheme.colors.textSecondary,
    divider: Boolean = false,
    dividerInset: Dp = TmSpacing.gutter + TmSize.avatarMd + TmSpacing.md,
) {
    val colors = TrackMateTheme.colors
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
                .defaultMinSize(minHeight = 64.dp)
                .padding(horizontal = TmSpacing.gutter, vertical = TmSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(TmSpacing.md))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = if (emphasized) FontWeight.Bold else FontWeight.SemiBold,
                    ),
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = if (emphasized) FontWeight.Medium else FontWeight.Normal,
                        ),
                        color = subtitleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = TmSpacing.xxs),
                    )
                }
            }
            if (trailing != null) {
                Spacer(Modifier.width(TmSpacing.sm))
                Row(verticalAlignment = Alignment.CenterVertically, content = trailing)
            }
        }
        if (divider) {
            HorizontalDivider(
                modifier = Modifier.padding(start = dividerInset),
                color = colors.border,
                thickness = TmSize.hairline,
            )
        }
    }
}

/** Uppercase section label above a group of rows. */
@Composable
fun TmSectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = TrackMateTheme.colors.textMuted,
        modifier = modifier.padding(horizontal = TmSpacing.gutter, vertical = TmSpacing.sm),
    )
}
