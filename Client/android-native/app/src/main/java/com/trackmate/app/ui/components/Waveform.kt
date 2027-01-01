package com.trackmate.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

private const val MinBarFraction = 0.12f
private const val BarWidthFraction = 0.6f

/**
 * Loudness bars with a playhead: tap or drag to seek (applied when the finger lifts). [progress]
 * is a lambda so playback only redraws the bars, without recomposing. The bars take the whole
 * touch area, so a long press on them is reported through [onLongPress] rather than reaching
 * whatever is behind.
 */
@Composable
fun TmWaveform(
    bars: List<Int>,
    progress: () -> Float,
    playedColor: Color,
    restColor: Color,
    label: String,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    onLongPress: () -> Unit = {},
) {
    var dragged by remember { mutableStateOf<Float?>(null) }
    val currentOnSeek by rememberUpdatedState(onSeek)
    val currentOnLongPress by rememberUpdatedState(onLongPress)
    val currentProgress by rememberUpdatedState(progress)

    Canvas(
        modifier = modifier
            // Merging keeps this a node of its own: inside a clickable parent (a chat bubble) it
            // would otherwise dissolve into it, and TalkBack couldn't reach the slider.
            .semantics(mergeDescendants = true) {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(currentProgress(), 0f..1f)
                setProgress { target ->
                    currentOnSeek(target.coerceIn(0f, 1f))
                    true
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onLongPress = { currentOnLongPress() },
                    onTap = { currentOnSeek((it.x / size.width).coerceIn(0f, 1f)) },
                )
            }
            // Claims horizontal drags before the row's swipe-to-reply sees them.
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        dragged?.let { currentOnSeek(it) }
                        dragged = null
                    },
                    onDragCancel = { dragged = null },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragged = (change.position.x / size.width).coerceIn(0f, 1f)
                    },
                )
            },
    ) {
        if (bars.isEmpty()) return@Canvas
        val slot = size.width / bars.size
        val barWidth = slot * BarWidthFraction
        val playedUntil = (dragged ?: currentProgress()) * size.width
        bars.forEachIndexed { index, bar ->
            val height = size.height * (bar / 100f).coerceIn(MinBarFraction, 1f)
            val left = index * slot + (slot - barWidth) / 2
            drawRoundRect(
                color = if (left + barWidth / 2 <= playedUntil) playedColor else restColor,
                topLeft = Offset(left, (size.height - height) / 2),
                size = Size(barWidth, height),
                cornerRadius = CornerRadius(barWidth / 2),
            )
        }
    }
}

/**
 * Keeps the display awake while [enabled]. A zero-size view of its own, rather than a flag on the
 * shared root view, so that several of these can't switch each other off.
 */
@Composable
fun KeepScreenOn(enabled: Boolean) {
    AndroidView(
        factory = { android.view.View(it) },
        update = { it.keepScreenOn = enabled },
        modifier = Modifier.size(0.dp),
    )
}
