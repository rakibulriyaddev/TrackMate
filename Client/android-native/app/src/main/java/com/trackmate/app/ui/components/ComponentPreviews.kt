package com.trackmate.app.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.trackmate.app.ui.theme.TmSpacing
import com.trackmate.app.ui.theme.TrackMateTheme

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ComponentGalleryPreview() {
    TrackMateTheme {
        val colors = TrackMateTheme.colors
        Column(
            modifier = Modifier.background(colors.bg).padding(bottom = TmSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(TmSpacing.md),
        ) {
            TmTopBar(title = "Weekend Hikers", subtitle = "4 members", onBack = {})
            TmPillTabs(listOf("All", "Unread"), 0, {}, Modifier.padding(horizontal = TmSpacing.gutter))
            TmListRow(
                title = "Alex Morgan",
                subtitle = "On my way!",
                emphasized = true,
                leading = { TmAvatar(name = "Alex Morgan", photoUrl = null, online = true) },
                trailing = { TmUnreadBadge(3) },
                onClick = {},
                divider = true,
            )
            TmListRow(
                title = "Sam Lee",
                subtitle = "See you there",
                leading = { TmAvatar(name = "Sam Lee", photoUrl = null, colorful = true, online = false) },
                trailing = { Icon(Icons.Default.ChevronRight, null, tint = colors.textMuted) },
                onClick = {},
            )
            Row(Modifier.padding(horizontal = TmSpacing.gutter), horizontalArrangement = Arrangement.spacedBy(TmSpacing.sm)) {
                TmTag("Admin")
                TmTag("1.2 km", container = colors.surface2, content = colors.textSecondary)
            }
            TmSearchField("", {}, "Search by name…", Modifier.fillMaxWidth().padding(horizontal = TmSpacing.gutter))
            Row(Modifier.padding(horizontal = TmSpacing.gutter), horizontalArrangement = Arrangement.spacedBy(TmSpacing.md)) {
                TmSecondaryButton("Cancel", {}, Modifier.weight(1f))
                TmPrimaryButton("Create group", {}, Modifier.weight(2f))
            }
            Row(Modifier.padding(horizontal = TmSpacing.gutter), horizontalArrangement = Arrangement.spacedBy(TmSpacing.md)) {
                TmPrimaryButton("Remove", {}, Modifier.weight(1f), destructive = true)
                TmPrimaryButton("Saving", {}, Modifier.weight(1f), loading = true)
                TmPrimaryButton("Disabled", {}, Modifier.weight(1f), enabled = false)
            }
            Row(Modifier.padding(horizontal = TmSpacing.gutter)) {
                TmGradientFab(Icons.Default.Add, "New conversation", {})
            }
        }
    }
}

@Preview(name = "Empty light", showBackground = true, heightDp = 360)
@Preview(name = "Empty dark", showBackground = true, heightDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun StatesPreview() {
    TrackMateTheme {
        Column(Modifier.background(TrackMateTheme.colors.bg)) {
            TmEmpty(
                icon = Icons.Outlined.ChatBubbleOutline,
                title = "No conversations yet",
                body = "Start one to share your location with friends.",
                actionLabel = "Start a conversation",
                onAction = {},
                modifier = Modifier.height(180.dp),
            )
            TmError(onRetry = {}, modifier = Modifier.height(180.dp))
        }
    }
}
