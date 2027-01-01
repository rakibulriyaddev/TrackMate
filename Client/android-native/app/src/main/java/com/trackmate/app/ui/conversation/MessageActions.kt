package com.trackmate.app.ui.conversation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Comment
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.outlined.AddReaction
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.trackmate.app.R
import com.trackmate.app.domain.model.ChatMessage
import com.trackmate.app.ui.components.TmConfirmDialog
import com.trackmate.app.ui.components.TmListRow
import com.trackmate.app.ui.components.TmModalSheet
import com.trackmate.app.ui.theme.TmSize
import com.trackmate.app.ui.theme.TmSpacing
import com.trackmate.app.ui.theme.TrackMateTheme

/** One-tap reactions at the top of the actions sheet; "+" opens the full emoji picker. */
private val QuickReactions = listOf("👍", "❤️", "😂", "😮", "😢", "🙏")

/**
 * Long-press sheet for one message: a quick-reaction strip (plus the full picker), then
 * Reply, Reply in thread, Copy, and — for the user's own messages — Edit and Delete (no Copy or
 * Edit on a voice message; Delete
 * asks for confirmation; it removes the message for everyone). Each callback is invoked after
 * the sheet has been asked to close. [onReplyInThread] null hides that row (inside a thread).
 */
@Composable
internal fun MessageActionsSheet(
    message: ChatMessage,
    isMine: Boolean,
    currentUserId: String?,
    onDismiss: () -> Unit,
    onReact: (String) -> Unit,
    onReply: () -> Unit,
    onReplyInThread: (() -> Unit)?,
    onCopy: (String) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    var showFullPicker by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val colors = TrackMateTheme.colors

    if (confirmDelete) {
        TmConfirmDialog(
            title = stringResource(R.string.chat_delete_confirm_title),
            body = stringResource(R.string.chat_delete_confirm_body),
            confirmLabel = stringResource(R.string.chat_action_delete),
            destructive = true,
            onConfirm = {
                confirmDelete = false
                onDismiss()
                onDelete()
            },
            onDismiss = {
                confirmDelete = false
                onDismiss()
            },
        )
        return
    }

    TmModalSheet(onDismiss = onDismiss) {
        if (showFullPicker) {
            EmojiPickerPanel(
                onEmojiSelected = { emoji ->
                    onDismiss()
                    onReact(emoji)
                },
                modifier = Modifier.navigationBarsPadding(),
            )
            return@TmModalSheet
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = TmSpacing.gutter, vertical = TmSpacing.sm),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (emoji in QuickReactions) {
                val mine = message.reactions.any { it.emoji == emoji && currentUserId in it.userIds }
                val label = stringResource(R.string.chat_cd_react_with, emoji)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(TmSize.minTouch)
                        .clip(CircleShape)
                        .background(if (mine) colors.chatAccent.copy(alpha = 0.16f) else colors.surface2)
                        .clickable(role = Role.Button, onClickLabel = label) {
                            onDismiss()
                            onReact(emoji)
                        }
                        .semantics { contentDescription = label },
                ) {
                    Text(emoji, style = MaterialTheme.typography.titleLarge)
                }
            }
            val moreLabel = stringResource(R.string.chat_cd_more_reactions)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(TmSize.minTouch)
                    .clip(CircleShape)
                    .background(colors.surface2)
                    .clickable(role = Role.Button, onClickLabel = moreLabel) { showFullPicker = true },
            ) {
                Icon(Icons.Outlined.AddReaction, contentDescription = moreLabel, tint = colors.textSecondary)
            }
        }

        ActionRow(Icons.AutoMirrored.Outlined.Reply, stringResource(R.string.chat_action_reply)) {
            onDismiss(); onReply()
        }
        if (onReplyInThread != null) {
            ActionRow(Icons.AutoMirrored.Outlined.Comment, stringResource(R.string.chat_action_reply_thread)) {
                onDismiss(); onReplyInThread()
            }
        }
        if (!message.text.isNullOrEmpty() && message.voice == null) {
            ActionRow(Icons.Outlined.ContentCopy, stringResource(R.string.action_copy)) {
                onDismiss(); onCopy(message.text)
            }
        }
        if (isMine) {
            if (message.voice == null) {
                ActionRow(Icons.Outlined.Edit, stringResource(R.string.chat_action_edit)) {
                    onDismiss(); onEdit()
                }
            }
            ActionRow(
                Icons.Outlined.Delete,
                stringResource(R.string.chat_action_delete),
                destructive = true,
            ) { confirmDelete = true }
        }
        Box(Modifier.navigationBarsPadding().padding(bottom = TmSpacing.sm))
    }
}

@Composable
private fun ActionRow(icon: ImageVector, label: String, destructive: Boolean = false, onClick: () -> Unit) {
    val colors = TrackMateTheme.colors
    val tint = if (destructive) colors.danger else colors.textPrimary
    TmListRow(
        title = label,
        titleColor = tint,
        onClick = onClick,
        leading = { Icon(icon, contentDescription = null, tint = tint) },
    )
}
