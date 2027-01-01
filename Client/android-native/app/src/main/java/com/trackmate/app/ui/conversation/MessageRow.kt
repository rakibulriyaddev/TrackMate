package com.trackmate.app.ui.conversation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Comment
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.trackmate.app.R
import com.trackmate.app.domain.model.ChatMessage
import com.trackmate.app.domain.model.MessageReaction
import com.trackmate.app.ui.components.TmAvatar
import com.trackmate.app.ui.components.formatRelativeTime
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
 * One chat message: optional sender label (first of a run), avatar column, the bubble, a
 * reactions row and thread chip under it, and a meta line (time and/or delivery ticks). Tap →
 * [onTap] (the caller retries a failed send or toggles the meta line); long-press →
 * [onLongPress] (the caller opens the message actions sheet). Swipe-to-reply, the actions sheet
 * and the thread are mirrored as TalkBack custom actions. [onOpenThread] null hides the thread
 * chip (used inside the thread screen itself). [isListened] only matters on a voice message,
 * which draws a [VoiceBubble] in place of text. [showAvatarColumn] false drops the avatar slot
 * entirely (no blank gutter).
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
    currentUserId: String?,
    memberNames: Map<String, String>,
    isListened: Boolean,
    voiceControls: VoiceControls,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onReply: () -> Unit,
    onToggleReaction: (String) -> Unit,
    onOpenThread: (() -> Unit)?,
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

            val haptics = LocalHapticFeedback.current
            val canAct = message.isActionable
            val tapLabel = stringResource(
                if (status == MsgStatus.FAILED) R.string.action_retry else R.string.chat_action_details,
            )
            val moreLabel = stringResource(R.string.chat_action_more)
            val replyLabel = stringResource(R.string.chat_action_reply)
            val threadLabel = stringResource(R.string.chat_action_open_thread)
            val longPress = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onLongPress()
            }
            Bubble(
                text = mentionHighlighted(message, memberNames, isMe),
                isMe = isMe,
                isLastInRun = isLastInRun,
                replyPreviewText = message.replyToMessageContent,
                quotedDeleted = message.replyToMessageId != null && message.replyToMessageContent == null,
                isDeleted = message.isDeleted,
                isEdited = message.editedAt != null && !message.isDeleted,
                modifier = Modifier
                    .semantics {
                        customActions = buildList {
                            if (canAct) {
                                add(CustomAccessibilityAction(replyLabel) { onReply(); true })
                                add(CustomAccessibilityAction(moreLabel) { onLongPress(); true })
                            }
                            if (onOpenThread != null && message.threadReplyCount > 0) {
                                add(CustomAccessibilityAction(threadLabel) { onOpenThread(); true })
                            }
                        }
                    }
                    .combinedClickable(
                        onClickLabel = tapLabel,
                        onLongClickLabel = if (canAct) moreLabel else null,
                        onLongClick = if (canAct) longPress else null,
                        onClick = onTap,
                    ),
                content = message.voice?.let { clip ->
                    {
                        VoiceBubble(
                            message = message,
                            clip = clip,
                            isMe = isMe,
                            isListened = isListened,
                            controls = voiceControls,
                            onLongPress = { if (canAct) longPress() },
                        )
                    }
                },
            )

            if (isMe && showAvatarColumn) {
                Spacer(Modifier.width(TmSpacing.sm))
                AvatarSlot(name = avatarName, photoUrl = photoUrl, show = isLastInRun, colorful = false, colorKey = null)
            }
        }

        if (message.reactions.isNotEmpty() && !message.isDeleted) {
            ReactionsRow(
                reactions = message.reactions,
                currentUserId = currentUserId,
                onToggle = onToggleReaction,
                modifier = Modifier.align(sideAlignment).then(metaPadding),
            )
        }
        if (onOpenThread != null && message.threadReplyCount > 0) {
            ThreadChip(
                replyCount = message.threadReplyCount,
                lastReplyAt = message.lastThreadReplyAt,
                onClick = onOpenThread,
                modifier = Modifier.align(sideAlignment).then(metaPadding),
            )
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
 * the bubble's clip so the ripple follows its shape. [content], if given, replaces [text].
 */
@Composable
internal fun Bubble(
    text: AnnotatedString,
    isMe: Boolean,
    isLastInRun: Boolean,
    replyPreviewText: String?,
    modifier: Modifier = Modifier,
    quotedDeleted: Boolean = false,
    isDeleted: Boolean = false,
    isEdited: Boolean = false,
    content: (@Composable () -> Unit)? = null,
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
            val quoteText = if (quotedDeleted) stringResource(R.string.chat_quote_deleted) else replyPreviewText
            if (!quoteText.isNullOrEmpty() && !isDeleted) {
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
                        quoteText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall.let {
                            if (quotedDeleted) it.copy(fontStyle = FontStyle.Italic) else it
                        },
                        color = if (isMe) colors.onBubbleMine.copy(alpha = 0.85f) else colors.textSecondary,
                    )
                }
            }
            val textColor = if (isMe) colors.onBubbleMine else colors.onBubbleTheirs
            if (isDeleted) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Outlined.Block,
                        contentDescription = null,
                        tint = textColor.copy(alpha = 0.7f),
                        modifier = Modifier.size(TickSize),
                    )
                    Spacer(Modifier.width(TmSpacing.xs))
                    Text(
                        stringResource(R.string.chat_message_deleted),
                        style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                        color = textColor.copy(alpha = 0.7f),
                    )
                }
            } else if (content != null) {
                content()
            } else {
                Text(
                    text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = textColor,
                )
                if (isEdited) {
                    Text(
                        stringResource(R.string.chat_edited),
                        style = MaterialTheme.typography.labelSmall,
                        color = textColor.copy(alpha = 0.7f),
                        modifier = Modifier.align(Alignment.End),
                    )
                }
            }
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

/**
 * The message text with each `@Name` of a mentioned user (names from [memberNames]) emphasized —
 * bold, plus the accent color on incoming bubbles (the outgoing gradient has no room for a
 * second color). Names that no longer resolve stay plain text.
 */
@Composable
private fun mentionHighlighted(message: ChatMessage, memberNames: Map<String, String>, isMe: Boolean): AnnotatedString {
    val text = message.text.orEmpty()
    val accent = TrackMateTheme.colors.chatAccent
    if (message.mentionedUserIds.isEmpty()) return AnnotatedString(text)
    val style = if (isMe) SpanStyle(fontWeight = FontWeight.Bold) else SpanStyle(fontWeight = FontWeight.Bold, color = accent)
    return buildAnnotatedString {
        append(text)
        for (userId in message.mentionedUserIds) {
            val name = memberNames[userId]?.takeIf { it.isNotBlank() } ?: continue
            val token = "@$name"
            var start = text.indexOf(token, ignoreCase = true)
            while (start >= 0) {
                addStyle(style, start, start + token.length)
                start = text.indexOf(token, start + token.length, ignoreCase = true)
            }
        }
    }
}

/** Emoji + count chips under a bubble; the user's own reactions are outlined in the accent. Tap toggles. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReactionsRow(
    reactions: List<MessageReaction>,
    currentUserId: String?,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrackMateTheme.colors
    FlowRow(
        modifier = modifier.padding(top = TmSpacing.xxs),
        horizontalArrangement = Arrangement.spacedBy(TmSpacing.xs),
    ) {
        for (reaction in reactions) {
            val mine = currentUserId != null && currentUserId in reaction.userIds
            val label = stringResource(
                if (mine) R.string.chat_cd_reaction_remove else R.string.chat_cd_reaction_add,
                reaction.emoji,
                reaction.userIds.size,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(TmShapes.pill)
                    .background(if (mine) colors.chatAccent.copy(alpha = 0.16f) else colors.surface2)
                    .border(TmSize.hairline, if (mine) colors.chatAccent else colors.border, TmShapes.pill)
                    .clickable(role = Role.Button, onClickLabel = label) { onToggle(reaction.emoji) }
                    .semantics { contentDescription = label }
                    .padding(horizontal = TmSpacing.sm, vertical = TmSpacing.xxs),
            ) {
                Text(reaction.emoji, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.width(TmSpacing.xxs))
                Text(
                    reaction.userIds.size.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (mine) colors.chatAccent else colors.textSecondary,
                )
            }
        }
    }
}

/** "3 replies · 14:05" under a thread root — opens the thread. */
@Composable
private fun ThreadChip(
    replyCount: Int,
    lastReplyAt: Instant?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrackMateTheme.colors
    val replies = pluralStringResource(R.plurals.chat_thread_replies, replyCount, replyCount)
    val yesterday = stringResource(R.string.chat_yesterday)
    val label = if (lastReplyAt != null) "$replies · ${formatRelativeTime(lastReplyAt, yesterday)}" else replies
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(TmShapes.pill)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = TmSpacing.sm, vertical = TmSpacing.xxs),
    ) {
        Icon(
            Icons.AutoMirrored.Outlined.Comment,
            contentDescription = null,
            tint = colors.chatAccent,
            modifier = Modifier.size(TickSize),
        )
        Spacer(Modifier.width(TmSpacing.xs))
        Text(label, style = MaterialTheme.typography.labelMedium, color = colors.chatAccent)
    }
}
