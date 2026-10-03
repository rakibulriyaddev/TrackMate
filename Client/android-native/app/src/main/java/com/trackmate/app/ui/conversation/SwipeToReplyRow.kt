package com.trackmate.app.ui.conversation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.trackmate.app.ui.theme.TmSize
import com.trackmate.app.ui.theme.TmSpacing
import com.trackmate.app.ui.theme.TrackMateTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val MaxDrag = 64.dp
private val TriggerDrag = 48.dp
private const val SettleMillis = 180

/**
 * Messenger-style rightward swipe-to-reply: the row follows the finger up to [MaxDrag], a haptic
 * tick fires the instant [TriggerDrag] is crossed, and releasing past it calls [onReply]; the row
 * then springs back. The reply glyph fades in with the drag. (TalkBack users get the
 * same action as a custom "Reply" action on the bubble — see [MessageRow].)
 */
@Composable
internal fun SwipeToReplyRow(onReply: () -> Unit, content: @Composable () -> Unit) {
    val colors = TrackMateTheme.colors
    val offsetX = remember { Animatable(0f) }
    var triggeredThisDrag by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val maxDragPx = with(density) { MaxDrag.toPx() }
    val triggerDragPx = with(density) { TriggerDrag.toPx() }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    // pointerInput(Unit) never restarts, so read the latest callback rather than the first one.
    val currentOnReply by rememberUpdatedState(onReply)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { triggeredThisDrag = false },
                    onDragEnd = {
                        if (triggeredThisDrag) currentOnReply()
                        scope.launch { offsetX.animateTo(0f, tween(SettleMillis)) }
                    },
                    onDragCancel = { scope.launch { offsetX.animateTo(0f, tween(SettleMillis)) } },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val next = (offsetX.value + dragAmount).coerceIn(0f, maxDragPx)
                        scope.launch { offsetX.snapTo(next) }
                        if (!triggeredThisDrag && next >= triggerDragPx) {
                            triggeredThisDrag = true
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    },
                )
            },
    ) {
        Icon(
            Icons.AutoMirrored.Rounded.Reply,
            contentDescription = null,
            tint = colors.chatAccent,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = TmSpacing.xs)
                .size(TmSize.iconMd)
                .alpha((offsetX.value / triggerDragPx).coerceIn(0f, 1f)),
        )
        Box(modifier = Modifier.offset { IntOffset(offsetX.value.roundToInt(), 0) }) {
            content()
        }
    }
}
