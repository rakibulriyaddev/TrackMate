package com.trackmate.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.trackmate.app.ui.theme.TmShapes
import com.trackmate.app.ui.theme.TmSize
import com.trackmate.app.ui.theme.TmSpacing
import com.trackmate.app.ui.theme.TrackMateTheme

/** Unread counter pill; caps at 99+. */
@Composable
fun TmUnreadBadge(count: Int, modifier: Modifier = Modifier) {
    val colors = TrackMateTheme.colors
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 20.dp, minHeight = 20.dp)
            .clip(TmShapes.pill)
            .background(colors.primary)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (count > 99) "99+" else "$count",
            style = MaterialTheme.typography.labelSmall,
            color = colors.onPrimary,
        )
    }
}

/** Small tonal label — roles ("Admin"), distances, counts. */
@Composable
fun TmTag(
    text: String,
    modifier: Modifier = Modifier,
    container: Color = TrackMateTheme.colors.primarySoft,
    content: Color = TrackMateTheme.colors.onPrimarySoft,
    icon: ImageVector? = null,
) {
    Row(
        modifier = modifier
            .clip(TmShapes.pill)
            .background(container)
            .padding(horizontal = TmSpacing.sm, vertical = TmSpacing.xxs + 1.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(12.dp))
            Spacer(Modifier.width(TmSpacing.xs))
        }
        Text(text, style = MaterialTheme.typography.labelSmall, color = content)
    }
}

/** Equal-width pill tabs (e.g. Home's All / Unread). */
@Composable
fun TmPillTabs(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrackMateTheme.colors
    Row(modifier = modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(TmSpacing.sm)) {
        labels.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val bg by animateColorAsState(if (selected) colors.primary else colors.surface, label = "pillBg")
            val fg by animateColorAsState(if (selected) colors.onPrimary else colors.textSecondary, label = "pillFg")
            val border by animateColorAsState(if (selected) colors.primary else colors.border, label = "pillBorder")
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .clip(TmShapes.pill)
                    .background(bg)
                    .border(TmSize.hairline, border, TmShapes.pill)
                    .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(index) }),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = MaterialTheme.typography.labelLarge, color = fg)
            }
        }
    }
}

/** Rounded-square tonal icon tile used as a list-row leading element. */
@Composable
fun TmIconTile(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    tint: Color = TrackMateTheme.colors.primary,
    container: Color = TrackMateTheme.colors.primarySoft,
) {
    Box(
        modifier = modifier.size(40.dp).clip(TmShapes.avatarSquare).background(container),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(TmSize.iconSm + 2.dp))
    }
}
