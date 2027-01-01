package com.trackmate.app.ui.conversation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.trackmate.app.R
import com.trackmate.app.core.audio.VoicePlaybackState
import com.trackmate.app.domain.model.ChatMessage
import com.trackmate.app.domain.model.VoiceClip
import com.trackmate.app.ui.components.TmWaveform
import com.trackmate.app.ui.theme.TmShapes
import com.trackmate.app.ui.theme.TmSize
import com.trackmate.app.ui.theme.TmSpacing
import com.trackmate.app.ui.theme.TrackMateTheme

private val WaveformWidth = 148.dp
private val WaveformHeight = 28.dp
private val DetailsHeight = 24.dp
private val MicSize = 14.dp
private val LoadingSize = 20.dp

/** Playback state and actions for the voice bubbles of one message list. [playback] is read only
 * inside the bubble it concerns, so a moving playhead doesn't recompose the list. */
@Stable
internal class VoiceControls(
    val playback: State<VoicePlaybackState>,
    val onToggle: (ChatMessage) -> Unit,
    val onSeek: (ChatMessage, Float) -> Unit,
    val onCycleSpeed: () -> Unit,
) {
    val isPlaying by derivedStateOf { playback.value.isPlaying }
}

/** [VoiceControls] for a screen showing [messages] (chronological). Also plays the next voice
 * message when one ends, while that screen is showing. */
@Composable
internal fun rememberVoiceControls(
    messages: List<ChatMessage>,
    viewModel: VoicePlaybackViewModel = hiltViewModel(),
): VoiceControls {
    val playback = viewModel.state.collectAsState()
    val currentMessages by rememberUpdatedState(messages)
    LaunchedEffect(viewModel) {
        viewModel.finished.collect { key -> currentMessages.nextVoiceAfter(key)?.let(viewModel::toggle) }
    }
    return remember(viewModel) {
        VoiceControls(playback, viewModel::toggle, viewModel::seek, viewModel::cycleSpeed)
    }
}

/**
 * Content of a voice message's bubble: play/pause, seekable waveform, and under it the time, the
 * listened mic (tinted once [isListened] — see the function of the same name) and, while this
 * clip is loaded, the speed button.
 */
@Composable
internal fun VoiceBubble(
    message: ChatMessage,
    clip: VoiceClip,
    isMe: Boolean,
    isListened: Boolean,
    controls: VoiceControls,
    onLongPress: () -> Unit,
) {
    val colors = TrackMateTheme.colors
    val content = if (isMe) colors.onBubbleMine else colors.onBubbleTheirs
    val accent = if (isMe) colors.onBubbleMine else colors.chatAccent
    val key = message.playbackKey
    val isLoaded by remember(key, controls) { derivedStateOf { controls.playback.value.key == key } }
    val isLoading by remember(key, controls) { derivedStateOf { isLoaded && controls.playback.value.isLoading } }
    val isPlaying by remember(key, controls) { derivedStateOf { isLoaded && controls.playback.value.isPlaying } }
    val speed by remember(controls) { derivedStateOf { controls.playback.value.speed } }

    Row(verticalAlignment = Alignment.CenterVertically) {
        PlayButton(
            isLoading = isLoading,
            isPlaying = isPlaying,
            tint = accent,
            onClick = { controls.onToggle(message) },
        )
        Spacer(Modifier.width(TmSpacing.xs))
        Column {
            TmWaveform(
                bars = clip.waveform,
                progress = { if (isLoaded) controls.playback.value.progress else 0f },
                playedColor = accent,
                restColor = content.copy(alpha = 0.35f),
                label = stringResource(R.string.chat_cd_voice_position),
                onSeek = { controls.onSeek(message, it) },
                onLongPress = onLongPress,
                modifier = Modifier.width(WaveformWidth).height(WaveformHeight),
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                // Fixed, so the bubble doesn't grow (and the list jump) when the speed button shows.
                modifier = Modifier.width(WaveformWidth).height(DetailsHeight),
            ) {
                // The clip's length, or how far in we are once it's loaded.
                val time by remember(key, clip, controls) {
                    derivedStateOf {
                        if (isLoaded) {
                            VoiceClip.formatElapsed(controls.playback.value.positionMs)
                        } else {
                            VoiceClip.formatClock(clip.durationMs)
                        }
                    }
                }
                Text(
                    time,
                    style = MaterialTheme.typography.labelSmall,
                    color = content.copy(alpha = 0.8f),
                )
                Spacer(Modifier.width(TmSpacing.xs))
                Icon(
                    Icons.Filled.Mic,
                    contentDescription = stringResource(
                        if (isListened) R.string.chat_cd_voice_listened else R.string.chat_cd_voice_not_listened,
                    ),
                    tint = when {
                        isListened && isMe -> colors.seenOnBubbleMine
                        isListened -> colors.seenTick
                        else -> content.copy(alpha = 0.6f)
                    },
                    modifier = Modifier.size(MicSize),
                )
                if (isLoaded) {
                    Spacer(Modifier.weight(1f))
                    SpeedButton(speed, content, controls.onCycleSpeed)
                }
            }
        }
    }
}

/** Round play/pause button with a spinner while the clip downloads. Shared with the preview. */
@Composable
internal fun PlayButton(isLoading: Boolean, isPlaying: Boolean, tint: Color, onClick: () -> Unit) {
    val label = stringResource(if (isPlaying) R.string.chat_cd_voice_pause else R.string.chat_cd_voice_play)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(TmSize.minTouch)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
    ) {
        if (isLoading) {
            CircularProgressIndicator(Modifier.size(LoadingSize), color = tint, strokeWidth = 2.dp)
        } else {
            Icon(
                if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(TmSize.iconLg),
            )
        }
    }
}

@Composable
private fun SpeedButton(speed: Float, tint: Color, onClick: () -> Unit) {
    val text = if (speed % 1f == 0f) "${speed.toInt()}×" else "$speed×"
    val label = stringResource(R.string.chat_cd_voice_speed, text)
    Box(
        // No minimumInteractiveComponentSize: it would take 48dp of layout inside the bubble.
        // Compose still extends a clickable's touch area to 48dp past its bounds.
        modifier = Modifier
            .clip(TmShapes.pill)
            .background(tint.copy(alpha = 0.16f))
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label }
            .padding(horizontal = TmSpacing.sm, vertical = TmSpacing.xxs),
    ) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = tint)
    }
}
