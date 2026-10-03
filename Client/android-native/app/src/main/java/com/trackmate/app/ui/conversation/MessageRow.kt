package com.trackmate.app.ui.conversation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.trackmate.app.R
import com.trackmate.app.domain.model.ChatMessage
import com.trackmate.app.ui.components.TmAvatar
import com.trackmate.app.ui.theme.TmShapes
import com.trackmate.app.ui.theme.TmSize
import com.trackmate.app.ui.theme.TmSpacing
import com.trackmate.app.ui.theme.TrackMateTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val TimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val DayMonthFormatter = DateTimeFormatter.ofPattern("EEE, d MMM")
private val DayMonthYearFormatter = DateTimeFormatter.ofPattern("d MMM yyyy")
private val TickSize = 14.dp
private val ReplyAccentWidth = 3.dp
private val TheirBubbleElevation = 2.dp
private const val BubbleMaxWidthFraction = 0.72f

/** Outgoing-message delivery state — derived client-side, never persisted per-message. */
internal enum class MsgStatus { PENDING, FAILED, SENT, DELIVERED, SEEN }

internal fun statusFor(
    message: ChatMessage,
    peerLastReadMessageOrder: Int?,
    isGroup: Boolean,
): MsgStatus {
    if (message.isFailed) return MsgStatus.FAILED
    if (message.isPending) return MsgStatus.PENDING
    if (peerLastReadMessageOrder != null && message.order <= peerLastReadMessageOrder) {
        return MsgStatus.SEEN
    }
    // Live delivered/read updates are only wired for DMs (ConversationViewModel.observeLiveEvents
    // skips both subscriptions for groups) — a group's `deliveredTo` only ever reflects whoever
    // had acked as of the last REST fetch, one member out of however many, and never updates
    // again for the rest of this screen's lifetime. Showing "Delivered" off that stale, partial
    // signal would be misleading, so groups stay SENT-only, consistent with never advancing past
    // it live either.
    if (!isGroup && message.deliveredTo.isNotEmpty()) return MsgStatus.DELIVERED
    return MsgStatus.SENT
}

internal fun sameDay(a: Instant, b: Instant): Boolean {
    val zone = ZoneId.systemDefault()
    return a.atZone(zone).toLocalDate() == b.atZone(zone).toLocalDate()
}

@Composable
private fun dayLabel(instant: Instant): String {
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val date = instant.atZone(zone).toLocalDate()
    return when (date) {
        today -> stringResource(R.string.chat_today)
        today.minusDays(1) -> stringResource(R.string.chat_yesterday)
        else -> date.format(if (date.year == today.year) DayMonthFormatter else DayMonthYearFormatter)
    }
}

/** Centered day pill ("Today", "Yesterday", "Mon, 3 Sep") above the first message of each day. */
@Composable
internal fun DateDivider(instant: Instant) {
    val colors = TrackMateTheme.colors
    Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = TmSpacing.md),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = dayLabel(instant),
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary,
            modifier = Modifier
                .clip(TmShapes.pill)
                .background(colors.surface2)
                .padding(horizontal = TmSpacing.md, vertical = TmSpacing.xs)
                .semantics { heading() },
        )
    }
}

/** Server-generated join/leave/etc. line — centered, muted, no bubble. */
@Composable
internal fun SystemMessageRow(text: String) {
    val colors = TrackMateTheme.colors
    Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = TmSpacing.sm, horizontal = TmSpacing.xl),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * One chat message: optional sender label (first of a run), avatar column, the bubble, and a
 * meta line (time and/or delivery ticks) under it. Tap → [onTap] (the caller retries a failed
 * send or toggles the meta line); long-press a text bubble → Copy menu, which hands the text to
 * [onCopy]. Swipe-to-reply is mirrored as a TalkBack custom action calling [onReply].
 * [showAvatarColumn] false drops the avatar slot entirely (no blank gutter).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MessageRow(
    message: ChatMessage,
    isMe: Boolean,
    senderLabel: String,
    showSenderLabel: Boolean,
    isLastInRun: Boolean,
    avatarName: String?,
    photoUrl: String?,
    showAvatarColumn: Boolean,
    status: MsgStatus?,
    showTicks: Boolean,
    showTime: Boolean,
    onTap: () -> Unit,
    onCopy: (String) -> Unit,
    onReply: () -> Unit,
) {
    val colors = TrackMateTheme.colors
    val avatarInset = if (showAvatarColumn) TmSize.avatarXs + TmSpacing.sm else 0.dp
    val sideAlignment = if (isMe) Alignment.End else Alignment.Start
    val metaPadding = Modifier.padding(
        start = if (isMe) 0.dp else avatarInset + TmSpacing.xs,
        end = if (isMe) avatarInset + TmSpacing.xs else 0.dp,
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = if (showSenderLabel) TmSpacing.sm else TmSpacing.xxs),
    ) {
        if (showSenderLabel) {
            Text(
                senderLabel,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(sideAlignment)
                    .then(metaPadding)
                    .padding(bottom = TmSpacing.xxs),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start,
            verticalAlignment = Alignment.Bottom,
        ) {
            if (!isMe && showAvatarColumn) {
                AvatarSlot(name = avatarName, photoUrl = photoUrl, show = isLastInRun, colorful = true, colorKey = message.senderId)
                Spacer(Modifier.width(TmSpacing.sm))
            }

            var menuOpen by remember { mutableStateOf(false) }
            val haptics = LocalHapticFeedback.current
            val text = message.text.orEmpty()
            val canCopy = text.isNotEmpty()
            val tapLabel = stringResource(
                if (status == MsgStatus.FAILED) R.string.action_retry else R.string.chat_action_details,
            )
            val copyLabel = stringResource(R.string.action_copy)
            val replyLabel = stringResource(R.string.chat_action_reply)
            Box {
                Bubble(
                    text = text,
                    isMe = isMe,
                    isLastInRun = isLastInRun,
                    replyPreviewText = message.replyToMessageContent,
                    modifier = Modifier
                        .semantics {
                            customActions = listOf(CustomAccessibilityAction(replyLabel) { onReply(); true })
                        }
                        .combinedClickable(
                            onClickLabel = tapLabel,
                            onLongClickLabel = if (canCopy) copyLabel else null,
                            onLongClick = if (canCopy) {
                                {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    menuOpen = true
                                }
                            } else {
                                null
                            },
                            onClick = onTap,
                        ),
                )
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(copyLabel) },
                        leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onCopy(text)
                        },
                    )
                }
            }

            if (isMe && showAvatarColumn) {
                Spacer(Modifier.width(TmSpacing.sm))
                AvatarSlot(name = avatarName, photoUrl = photoUrl, show = isLastInRun, colorful = false, colorKey = null)
            }
        }

        val tickStatus = status.takeIf { showTicks }
        AnimatedVisibility(
            visible = showTime || tickStatus != null,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
            modifier = Modifier.align(sideAlignment),
        ) {
            Row(
                modifier = metaPadding.padding(top = TmSpacing.xxs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showTime) {
                    Text(
                        message.sentAt.atZone(ZoneId.systemDefault()).format(TimeFormatter),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted,
                    )
                }
                if (showTime && tickStatus != null) Spacer(Modifier.width(TmSpacing.xs))
                if (tickStatus != null) StatusTicks(tickStatus)
            }
        }
    }
}

/**
 * Reserves the avatar column even when [show] is false, so mid-run bubbles stay aligned under
 * the avatar drawn on the run's last bubble.
 */
@Composable
internal fun AvatarSlot(name: String?, photoUrl: String?, show: Boolean, colorful: Boolean, colorKey: String?) {
    Box(modifier = Modifier.size(TmSize.avatarXs)) {
        if (show) {
            TmAvatar(
                name = name,
                photoUrl = photoUrl,
                size = TmSize.avatarXs,
                colorful = colorful,
                colorKey = colorKey,
            )
        }
    }
}

/**
 * Message bubble: brand gradient for own messages, a raised surface for others (hairline border
 * instead of a shadow in dark mode, where shadows don't read). [modifier] is applied inside
 * the bubble's clip so the ripple follows its shape.
 */
@Composable
internal fun Bubble(
    text: String,
    isMe: Boolean,
    isLastInRun: Boolean,
    replyPreviewText: String?,
    modifier: Modifier = Modifier,
) {
    val colors = TrackMateTheme.colors
    val shape = TmShapes.bubble(isMe, isLastInRun)
    val maxWidth = LocalConfiguration.current.screenWidthDp.dp * BubbleMaxWidthFraction
    val raised = !isMe && !colors.isDark
    val outlined = !isMe && colors.isDark

    Box(
        modifier = Modifier
            .widthIn(max = maxWidth)
            .then(
                if (raised) {
                    Modifier.shadow(TheirBubbleElevation, shape, ambientColor = colors.shadow, spotColor = colors.shadow)
                } else {
                    Modifier
                },
            )
            .clip(shape)
            .then(if (isMe) Modifier.background(colors.bubbleMineGradient) else Modifier.background(colors.bubbleTheirs))
            .then(if (outlined) Modifier.border(TmSize.hairline, colors.border, shape) else Modifier)
            .then(modifier)
            .padding(horizontal = TmSpacing.md, vertical = TmSpacing.sm),
    ) {
        Column {
            if (!replyPreviewText.isNullOrEmpty()) {
                val accent = if (isMe) colors.onBubbleMine.copy(alpha = 0.7f) else colors.chatAccent
                val fill = if (isMe) colors.onBubbleMine.copy(alpha = 0.16f) else colors.onBubbleTheirs.copy(alpha = 0.06f)
                Box(
                    modifier = Modifier
                        .padding(bottom = TmSpacing.xs)
                        .clip(MaterialTheme.shapes.extraSmall)
                        .background(fill)
                        .drawBehind {
                            drawRect(color = accent, size = Size(ReplyAccentWidth.toPx(), size.height))
                        }
                        .padding(start = TmSpacing.md, end = TmSpacing.sm, top = TmSpacing.xs, bottom = TmSpacing.xs),
                ) {
                    Text(
                        replyPreviewText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isMe) colors.onBubbleMine.copy(alpha = 0.85f) else colors.textSecondary,
                    )
                }
            }
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isMe) colors.onBubbleMine else colors.onBubbleTheirs,
            )
        }
    }
}

/** Single icon for an outgoing message's [MsgStatus], labelled for TalkBack. */
@Composable
internal fun StatusTicks(status: MsgStatus) {
    val colors = TrackMateTheme.colors
    val (icon: ImageVector, labelRes: Int) = when (status) {
        MsgStatus.PENDING -> Icons.Filled.Schedule to R.string.chat_status_sending
        MsgStatus.FAILED -> Icons.Outlined.ErrorOutline to R.string.chat_status_failed
        MsgStatus.SENT -> Icons.Filled.Check to R.string.chat_status_sent
        MsgStatus.DELIVERED -> Icons.Filled.DoneAll to R.string.chat_status_delivered
        MsgStatus.SEEN -> Icons.Filled.DoneAll to R.string.chat_status_seen
    }
    val tint = when (status) {
        MsgStatus.FAILED -> colors.danger
        MsgStatus.SEEN -> colors.seenTick
        else -> colors.textMuted
    }
    Icon(icon, contentDescription = stringResource(labelRes), tint = tint, modifier = Modifier.size(TickSize))
}
