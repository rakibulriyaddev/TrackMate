package com.trackmate.app.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.trackmate.app.R
import com.trackmate.app.domain.model.Conversation
import com.trackmate.app.ui.components.TmAvatar
import com.trackmate.app.ui.components.TmListRow
import com.trackmate.app.ui.components.TmUnreadBadge
import com.trackmate.app.ui.components.formatRelativeTime
import com.trackmate.app.ui.theme.TmSpacing
import com.trackmate.app.ui.theme.TrackMateTheme

/** One Home list tile: avatar (+ presence for DMs), title, last-message preview, time, unread. */
@Composable
internal fun ConversationTile(conversation: Conversation, onTap: () -> Unit, modifier: Modifier = Modifier) {
    val colors = TrackMateTheme.colors
    val time = formatRelativeTime(conversation.updatedAt, stringResource(R.string.home_yesterday))
    TmListRow(
        modifier = modifier,
        title = conversation.title,
        subtitle = conversation.lastMessagePreview,
        emphasized = conversation.hasUnread,
        subtitleColor = if (conversation.hasUnread) colors.textPrimary else colors.textSecondary,
        onClick = onTap,
        divider = true,
        leading = {
            TmAvatar(
                name = conversation.title,
                photoUrl = conversation.photoUrl,
                initial = conversation.avatarInitial,
                online = if (!conversation.isGroup && conversation.isActive) true else null,
            )
        },
        trailing = {
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = time,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (conversation.hasUnread) colors.primary else colors.textMuted,
                )
                Spacer(Modifier.height(TmSpacing.xs + 2.dp))
                if (conversation.hasUnread) {
                    TmUnreadBadge(conversation.unreadCount)
                } else {
                    Icon(
                        Icons.Filled.ChevronRight,
                        contentDescription = null,
                        tint = colors.textMuted,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        },
    )
}
