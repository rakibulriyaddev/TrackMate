package com.trackmate.app.ui.conversation

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.trackmate.app.R
import com.trackmate.app.core.audio.VoicePlaybackState
import com.trackmate.app.core.audio.VoiceRecording
import com.trackmate.app.domain.model.VoiceClip
import com.trackmate.app.ui.components.TmConfirmDialog
import com.trackmate.app.ui.components.TmWaveform
import com.trackmate.app.ui.theme.TmShapes
import com.trackmate.app.ui.theme.TmSize
import com.trackmate.app.ui.theme.TmSpacing
import com.trackmate.app.ui.theme.TrackMateTheme

/** Shorter presses are taps: they explain the button instead of recording. */
private const val HoldDelayMs = 200L
private val CancelDrag = 96.dp
private val LockDrag = 72.dp
private val LockHintWidth = 40.dp
private val LockHintHeight = 72.dp
private val LockHintLift = (-72).dp
private val RecordingDotSize = 10.dp
private val PreviewWaveformHeight = 28.dp
private const val HeldMicScale = 1.25f

/** What the mic gesture does; every recording started with [onStart] ends in exactly one of
 * [onRelease], [onCancel], [onLock] or [onInterrupted]. */
internal class MicGestureActions(
    /** False if recording couldn't start, which ends the gesture. */
    val onStart: () -> Boolean,
    val onRelease: () -> Unit,
    val onCancel: () -> Unit,
    val onLock: () -> Unit,
    /** The system took the touch away — not a deliberate release, so it mustn't send. */
    val onInterrupted: () -> Unit,
    val onTap: () -> Unit,
    /** Starts hands-free recording, for TalkBack, where holding and sliding isn't practical. */
    val onAccessibilityClick: () -> Unit,
)

/**
 * The composer's mic: hold to record, release to send, slide toward the start to cancel, slide up
 * to lock. Must stay in the composition, in place, for the whole gesture. [onDrag] reports the
 * progress toward cancelling, 0–1.
 */
@Composable
internal fun MicButton(
    isRecording: Boolean,
    actions: MicGestureActions,
    onDrag: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrackMateTheme.colors
    val haptics = LocalHapticFeedback.current
    val towardStart = if (LocalLayoutDirection.current == LayoutDirection.Rtl) 1f else -1f
    val current by rememberUpdatedState(actions)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val label = stringResource(R.string.chat_cd_voice_record)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(TmSize.minTouch)
            .semantics {
                role = Role.Button
                contentDescription = label
                onClick { current.onAccessibilityClick(); true }
            }
            .pointerInput(towardStart) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    var endedEarly = false
                    withTimeoutOrNull(HoldDelayMs) {
                        val up = waitForUpOrCancellation()
                        endedEarly = true
                        if (up != null) current.onTap()
                    }
                    if (endedEarly || !current.onStart()) return@awaitEachGesture
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)

                    var settled = false
                    try {
                        while (!settled) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed) {
                                settled = true
                                // A cancelled touch arrives as an already-consumed "up".
                                if (change == null || change.isConsumed) current.onInterrupted() else current.onRelease()
                                continue
                            }
                            change.consume()
                            val slide = (change.position.x - down.position.x) * towardStart
                            val rise = down.position.y - change.position.y
                            currentOnDrag((slide / CancelDrag.toPx()).coerceIn(0f, 1f))
                            if (slide >= CancelDrag.toPx()) {
                                settled = true
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                current.onCancel()
                            } else if (rise >= LockDrag.toPx()) {
                                settled = true
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                current.onLock()
                            }
                        }
                    } finally {
                        currentOnDrag(0f)
                        if (!settled) current.onInterrupted() // left the screen mid-hold
                    }
                }
            },
    ) {
        if (isRecording) LockHint(Modifier.align(Alignment.BottomCenter))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(TmSize.minTouch)
                .graphicsLayer {
                    val scale = if (isRecording) HeldMicScale else 1f
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .background(colors.chatAccent),
        ) {
            Icon(
                Icons.Rounded.Mic,
                contentDescription = null,
                tint = colors.onChatAccent,
                modifier = Modifier.size(TmSize.iconMd),
            )
        }
    }
}

/** "Slide up to lock" pill floating above the held mic. */
@Composable
private fun LockHint(modifier: Modifier = Modifier) {
    val colors = TrackMateTheme.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly,
        modifier = modifier
            .offset(y = LockHintLift)
            .requiredWidth(LockHintWidth)
            .requiredHeight(LockHintHeight)
            .clip(TmShapes.pill)
            .background(colors.surface2),
    ) {
        Icon(
            Icons.Outlined.Lock,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(TmSize.iconSm),
        )
        Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = null, tint = colors.textSecondary)
    }
}

/** Covers the text field while the mic is held: timer, and a hint that fades as the finger slides
 * toward cancelling ([cancelProgress], 0–1). */
@Composable
internal fun HeldRecordingStatus(
    recording: VoiceComposerState.Recording,
    cancelProgress: () -> Float,
    modifier: Modifier = Modifier,
) {
    val colors = TrackMateTheme.colors
    Row(
        modifier = modifier.background(colors.surface).padding(start = TmSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RecordingTimer(recording)
        Spacer(Modifier.weight(1f))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.graphicsLayer { alpha = 1f - cancelProgress() },
        ) {
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = null,
                tint = colors.textSecondary,
            )
            Text(
                stringResource(R.string.chat_voice_slide_to_cancel),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
        }
        Spacer(Modifier.weight(1f))
    }
}

/** Hands-free recording: delete, timer, stop (to listen first), send. */
@Composable
internal fun LockedRecordingBar(
    recording: VoiceComposerState.Recording,
    onDiscard: () -> Unit,
    onStop: () -> Unit,
    onSend: () -> Unit,
) {
    val colors = TrackMateTheme.colors
    VoiceBar(onDiscard = onDiscard, onSend = onSend) {
        RecordingTimer(recording)
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onStop) {
            Icon(
                Icons.Rounded.Stop,
                contentDescription = stringResource(R.string.chat_cd_voice_stop),
                tint = colors.danger,
            )
        }
    }
}

/** A finished recording waiting to be sent: delete, play, seekable waveform, length, send. */
@Composable
internal fun VoicePreviewBar(
    recording: VoiceRecording,
    playbackKey: String,
    playback: VoicePlaybackState,
    onDiscard: () -> Unit,
    onToggle: () -> Unit,
    onSeek: (Float) -> Unit,
    onSend: () -> Unit,
) {
    val colors = TrackMateTheme.colors
    val active = playback.takeIf { it.key == playbackKey }
    VoiceBar(onDiscard = onDiscard, onSend = onSend) {
        PlayButton(
            isLoading = active?.isLoading == true,
            isPlaying = active?.isPlaying == true,
            tint = colors.chatAccent,
            onClick = onToggle,
        )
        TmWaveform(
            bars = recording.waveform,
            progress = { active?.progress ?: 0f },
            playedColor = colors.chatAccent,
            restColor = colors.textMuted,
            label = stringResource(R.string.chat_cd_voice_position),
            onSeek = onSeek,
            modifier = Modifier.weight(1f).height(PreviewWaveformHeight),
        )
        Spacer(Modifier.width(TmSpacing.sm))
        Text(
            active?.let { VoiceClip.formatElapsed(it.positionMs) } ?: VoiceClip.formatClock(recording.durationMs),
            style = MaterialTheme.typography.labelMedium,
            color = colors.textSecondary,
        )
    }
}

/** Shared frame of the two bars that replace the input row. */
@Composable
private fun VoiceBar(
    onDiscard: () -> Unit,
    onSend: () -> Unit,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = TrackMateTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = TmSpacing.xs, vertical = TmSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onDiscard) {
            Icon(
                Icons.Outlined.Delete,
                contentDescription = stringResource(R.string.chat_cd_voice_discard),
                tint = colors.textSecondary,
            )
        }
        content()
        Spacer(Modifier.width(TmSpacing.xs))
        FilledIconButton(
            onClick = onSend,
            modifier = Modifier.size(TmSize.minTouch),
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = colors.chatAccent,
                contentColor = colors.onChatAccent,
            ),
        ) {
            Icon(
                Icons.AutoMirrored.Rounded.Send,
                contentDescription = stringResource(R.string.chat_cd_voice_send),
                modifier = Modifier.size(TmSize.iconMd),
            )
        }
    }
}

/** Red dot that swells with the sound level, and the elapsed time. */
@Composable
private fun RecordingTimer(recording: VoiceComposerState.Recording) {
    val colors = TrackMateTheme.colors
    val label = stringResource(R.string.chat_cd_voice_recording)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.semantics { contentDescription = label },
    ) {
        Box(
            Modifier
                .size(RecordingDotSize)
                .graphicsLayer {
                    scaleX = 1f + recording.level
                    scaleY = 1f + recording.level
                }
                .clip(CircleShape)
                .background(colors.danger),
        )
        Spacer(Modifier.width(TmSpacing.md))
        Text(
            VoiceClip.formatElapsed(recording.elapsedMs),
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textPrimary,
        )
    }
}

/**
 * Microphone permission, asked for on first use. The returned function says whether recording may
 * start now; if not, it has asked — or, once Android stops showing its prompt, explained how to
 * allow it in Settings.
 */
@Composable
internal fun rememberMicPermission(): () -> Boolean {
    val context = LocalContext.current
    var showSettingsDialog by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val canAskAgain = context.findActivity()
            ?.let { ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.RECORD_AUDIO) }
            ?: false
        if (!granted && !canAskAgain) showSettingsDialog = true
    }

    if (showSettingsDialog) {
        TmConfirmDialog(
            title = stringResource(R.string.chat_voice_permission_title),
            body = stringResource(R.string.chat_voice_permission_body),
            confirmLabel = stringResource(R.string.chat_voice_open_settings),
            onConfirm = {
                showSettingsDialog = false
                context.startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null),
                    ),
                )
            },
            onDismiss = { showSettingsDialog = false },
        )
    }

    return {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) launcher.launch(Manifest.permission.RECORD_AUDIO)
        granted
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
