package com.trackmate.app.ui.conversation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.trackmate.app.R
import com.trackmate.app.ui.theme.TmShapes
import com.trackmate.app.ui.theme.TmSize
import com.trackmate.app.ui.theme.TmSpacing
import com.trackmate.app.ui.theme.TrackMateTheme

private val ReplyAccentWidth = 3.dp
private val ReplyAccentHeight = 32.dp
private val SendSpinnerSize = 18.dp

/** Reply- or edit-in-progress strip above the input: brand accent, title ("Replying to …" /
 * "Editing message"), the quoted/edited text, and a cancel button labelled [cancelLabel]. */
@Composable
internal fun ReplyPreviewBar(
    title: String,
    text: String,
    onCancel: () -> Unit,
    cancelLabel: String = stringResource(R.string.chat_cd_cancel_reply),
) {
    val colors = TrackMateTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = TmSpacing.gutter, top = TmSpacing.sm, end = TmSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(ReplyAccentWidth)
                .height(ReplyAccentHeight)
                .clip(TmShapes.pill)
                .background(colors.chatAccentGradient),
        )
        Spacer(Modifier.width(TmSpacing.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.labelMedium,
                color = colors.chatAccent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onCancel) {
            Icon(
                Icons.Filled.Close,
                contentDescription = cancelLabel,
                tint = colors.textSecondary,
            )
        }
    }
}

/**
 * Composer row: emoji/keyboard toggle, multi-line field (IME action = Send), and the brand send
 * button, disabled while the field is blank and showing a spinner while a send is in flight.
 * Focusing the field calls [onFieldFocused] so the caller can close the emoji panel.
 *
 * With [allowVoice], a blank field shows the mic instead of Send. While it's held, [recording] is
 * set and its status covers the field — covers, not replaces: removing a focused field would close
 * the keyboard, and the row would jump away from under the finger.
 */
@Composable
internal fun InputBar(
    text: TextFieldValue,
    onTextChange: (TextFieldValue) -> Unit,
    sending: Boolean,
    focusRequester: FocusRequester,
    showEmojiPicker: Boolean,
    onToggleEmojiPicker: () -> Unit,
    onFieldFocused: () -> Unit,
    onSend: () -> Unit,
    allowVoice: Boolean,
    recording: VoiceComposerState.Recording?,
    micActions: MicGestureActions,
) {
    val colors = TrackMateTheme.colors
    val hasText = text.text.isNotBlank()
    var cancelProgress by remember { mutableFloatStateOf(0f) }
    // Single-line TextField is 56dp, buttons 48dp: lift the buttons so they center on one line
    // and stay pinned to the bottom as the field grows.
    val buttonLift = Modifier.padding(bottom = TmSpacing.xs)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = TmSpacing.xs, vertical = TmSpacing.sm),
        verticalAlignment = Alignment.Bottom,
    ) {
        Box(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.Bottom) {
                IconButton(onClick = onToggleEmojiPicker, modifier = buttonLift) {
                    Icon(
                        if (showEmojiPicker) Icons.Outlined.Keyboard else Icons.Outlined.EmojiEmotions,
                        contentDescription = stringResource(
                            if (showEmojiPicker) R.string.chat_cd_show_keyboard else R.string.chat_cd_show_emoji,
                        ),
                        tint = colors.textSecondary,
                    )
                }
                TextField(
                    value = text,
                    onValueChange = onTextChange,
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester)
                        .onFocusChanged { if (it.isFocused) onFieldFocused() },
                    placeholder = { Text(stringResource(R.string.chat_input_hint)) },
                    textStyle = MaterialTheme.typography.bodyLarge,
                    shape = MaterialTheme.shapes.extraLarge,
                    maxLines = 5,
                    colors = TextFieldDefaults.colors(
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                        focusedContainerColor = colors.surface2,
                        unfocusedContainerColor = colors.surface2,
                        cursorColor = colors.chatAccent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent,
                        focusedPlaceholderColor = colors.textMuted,
                        unfocusedPlaceholderColor = colors.textMuted,
                    ),
                    // imeAction = Send is required for KeyboardActions.onSend to fire from the keyboard's
                    // own action key — without it the IME shows its default action and send does nothing.
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Send,
                    ),
                    keyboardActions = KeyboardActions(onSend = { onSend() }),
                )
            }
            if (recording != null) {
                HeldRecordingStatus(recording, cancelProgress = { cancelProgress }, modifier = Modifier.matchParentSize())
            }
        }
        Spacer(Modifier.width(TmSpacing.xs))
        if (recording != null || (allowVoice && !hasText && !sending)) {
            MicButton(
                isRecording = recording != null,
                actions = micActions,
                onDrag = { cancelProgress = it },
                modifier = buttonLift,
            )
        } else {
            FilledIconButton(
                onClick = onSend,
                enabled = hasText && !sending,
                modifier = buttonLift.size(TmSize.minTouch),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = colors.chatAccent,
                    contentColor = colors.onChatAccent,
                    disabledContainerColor = colors.surface2,
                    disabledContentColor = colors.textMuted,
                ),
            ) {
                if (sending) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(SendSpinnerSize),
                        strokeWidth = 2.dp,
                        color = colors.chatAccent,
                    )
                } else {
                    Icon(
                        Icons.AutoMirrored.Rounded.Send,
                        contentDescription = stringResource(R.string.chat_cd_send),
                        modifier = Modifier.size(TmSize.iconMd),
                    )
                }
            }
        }
    }
}
