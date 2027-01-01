package com.trackmate.app.ui.conversation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.navigation.compose.hiltViewModel
import com.trackmate.app.R
import com.trackmate.app.core.audio.VoiceRecording
import com.trackmate.app.domain.model.ChatMessage
import com.trackmate.app.ui.components.KeepScreenOn
import com.trackmate.app.ui.components.TmAvatar
import com.trackmate.app.ui.components.TmListRow
import com.trackmate.app.ui.theme.TmSize
import com.trackmate.app.ui.theme.TmSpacing
import com.trackmate.app.ui.theme.TrackMateTheme
import kotlinx.coroutines.delay

/** Longest `@query` (after the `@`) still treated as an in-progress mention. */
private const val MaxMentionQueryLength = 30
private const val MaxMentionSuggestions = 5
private const val HintMillis = 2_500L

/**
 * The chat composer shared by the main chat and the thread screen: reply-or-edit preview bar,
 * @mention suggestions (only when [mentionCandidates] is non-empty, i.e. in groups), the input
 * row, and the emoji panel that swaps with the keyboard. Owns the draft text. Entering edit mode
 * ([editingMessage] becomes non-null) prefills the draft with that message's text; leaving it
 * without sending clears the draft. [onSend] gets the raw draft text — the ViewModel trims it,
 * routes it to send or edit, and derives mentions from it.
 *
 * With nothing typed, the mic records a voice message; a locked or finished recording replaces the
 * input row until it's sent ([onSendVoice]) or discarded. The draft recording lives in [voice].
 *
 * Pads itself above the gesture navigation bar; the caller applies `imePadding` above it.
 */
@Composable
internal fun ChatComposer(
    replyingTo: ChatMessage?,
    editingMessage: ChatMessage?,
    currentUserId: String?,
    sending: Boolean,
    mentionCandidates: List<MentionCandidate>,
    focusRequester: FocusRequester,
    onCancelReply: () -> Unit,
    onCancelEdit: () -> Unit,
    onSend: (String) -> Unit,
    onSendVoice: (VoiceRecording) -> Unit,
    voice: VoiceComposerViewModel = hiltViewModel(),
) {
    val colors = TrackMateTheme.colors
    val focusManager = LocalFocusManager.current
    var messageText by remember { mutableStateOf(TextFieldValue("")) }
    var showEmojiPicker by remember { mutableStateOf(false) }

    val voiceState by voice.state.collectAsState()
    val recording = voiceState as? VoiceComposerState.Recording
    var hint by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(hint) {
        if (hint != null) {
            delay(HintMillis)
            hint = null
        }
    }
    val micAllowed = rememberMicPermission()
    val startRecording = { locked: Boolean ->
        hint = null
        micAllowed() && voice.start(locked).also { started ->
            if (!started) hint = R.string.chat_voice_mic_unavailable
        }
    }
    val sendVoice = {
        val finished = voice.take()
        if (finished != null) onSendVoice(finished) else hint = R.string.chat_voice_hold_hint
    }

    BackHandler(enabled = showEmojiPicker) { showEmojiPicker = false }
    // Back shouldn't throw away a recording in progress: it stops it, a second Back then leaves.
    BackHandler(enabled = recording != null) { voice.stopToPreview() }

    // Enter edit mode → prefill with the message text, caret at the end, keyboard up. Leaving
    // edit mode (cancel, or the message got deleted) → drop the half-edited draft. A successful
    // save already cleared the field in onSend, so that case is a no-op.
    var lastEditingId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(editingMessage?.id) {
        val editing = editingMessage
        if (editing != null) {
            // Editing needs the text field; the recording is back once the edit is done.
            voice.stopToPreview()
            val text = editing.text.orEmpty()
            messageText = TextFieldValue(text, TextRange(text.length))
            focusRequester.requestFocusIfShown()
        } else if (lastEditingId != null) {
            messageText = TextFieldValue("")
        }
        lastEditingId = editing?.id
    }

    // Keeps the last bar content around while it animates out after a cancel/send.
    val barTarget = editingMessage ?: replyingTo
    var displayedBar by remember { mutableStateOf<Pair<ChatMessage, Boolean>?>(null) }
    LaunchedEffect(barTarget) { if (barTarget != null) displayedBar = barTarget to (editingMessage != null) }

    val mentionQuery = activeMentionQuery(messageText).takeIf { mentionCandidates.isNotEmpty() }
    val suggestions = mentionQuery?.let { query ->
        mentionCandidates
            .filter { it.userId != currentUserId && it.name.isNotBlank() }
            .filter { candidate ->
                query.text.isEmpty() ||
                    candidate.name.split(' ').any { part -> part.startsWith(query.text, ignoreCase = true) } ||
                    candidate.name.startsWith(query.text, ignoreCase = true)
            }
            .take(MaxMentionSuggestions)
    }.orEmpty()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .navigationBarsPadding(),
    ) {
        HorizontalDivider(color = colors.border, thickness = TmSize.hairline)

        AnimatedVisibility(visible = suggestions.isNotEmpty()) {
            Column {
                for (candidate in suggestions) {
                    TmListRow(
                        title = candidate.name,
                        onClick = {
                            val query = mentionQuery ?: return@TmListRow
                            val insert = "@${candidate.name} "
                            val newText = messageText.text.replaceRange(query.start, query.end, insert)
                            messageText = TextFieldValue(newText, TextRange(query.start + insert.length))
                        },
                        leading = { TmAvatar(name = candidate.name, photoUrl = candidate.photoUrl, size = TmSize.avatarXs) },
                    )
                }
                HorizontalDivider(color = colors.border, thickness = TmSize.hairline)
            }
        }

        AnimatedVisibility(
            visible = barTarget != null,
            enter = expandVertically(expandFrom = Alignment.Bottom) + slideInVertically { it / 2 } + fadeIn(),
            exit = shrinkVertically(shrinkTowards = Alignment.Bottom) + slideOutVertically { it / 2 } + fadeOut(),
        ) {
            val (target, isEdit) = barTarget?.let { it to (editingMessage != null) } ?: displayedBar ?: return@AnimatedVisibility
            if (isEdit) {
                ReplyPreviewBar(
                    title = stringResource(R.string.chat_editing),
                    text = target.text.orEmpty(),
                    onCancel = onCancelEdit,
                    cancelLabel = stringResource(R.string.chat_cd_cancel_edit),
                )
            } else {
                ReplyPreviewBar(
                    title = if (target.senderId == currentUserId) {
                        stringResource(R.string.chat_replying_to_self)
                    } else {
                        stringResource(R.string.chat_replying_to, target.senderName)
                    },
                    text = target.text.orEmpty(),
                    onCancel = onCancelReply,
                )
            }
        }

        KeepScreenOn(recording != null)
        AnimatedVisibility(visible = hint != null) {
            Text(
                stringResource(hint ?: R.string.chat_voice_hold_hint),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                textAlign = TextAlign.End,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = TmSpacing.gutter, end = TmSpacing.gutter, top = TmSpacing.sm),
            )
        }

        val preview = (voiceState as? VoiceComposerState.Preview)?.recording
        if (editingMessage == null && preview != null) {
            val playback by voice.playback.collectAsState()
            VoicePreviewBar(
                recording = preview,
                playbackKey = voice.previewKey(preview),
                playback = playback,
                onDiscard = voice::discard,
                onToggle = { voice.togglePreview(preview) },
                onSeek = { voice.seekPreview(preview, it) },
                onSend = sendVoice,
            )
        } else if (recording?.locked == true) {
            LockedRecordingBar(
                recording = recording,
                onDiscard = voice::discard,
                onStop = voice::stopToPreview,
                onSend = sendVoice,
            )
        } else {
            InputBar(
                allowVoice = editingMessage == null,
                recording = recording,
                micActions = MicGestureActions(
                    onStart = { startRecording(false) },
                    onRelease = sendVoice,
                    onCancel = voice::discard,
                    onLock = voice::lock,
                    onInterrupted = voice::stopToPreview,
                    onTap = { hint = R.string.chat_voice_hold_hint },
                    onAccessibilityClick = { startRecording(true) },
                ),
                text = messageText,
                onTextChange = { messageText = it },
                sending = sending,
                focusRequester = focusRequester,
                showEmojiPicker = showEmojiPicker,
                onToggleEmojiPicker = {
                    if (showEmojiPicker) {
                        showEmojiPicker = false
                    } else {
                        // The emoji panel and the system keyboard are mutually exclusive.
                        focusManager.clearFocus()
                        showEmojiPicker = true
                    }
                },
                onFieldFocused = { if (showEmojiPicker) showEmojiPicker = false },
                onSend = {
                    if (messageText.text.isNotBlank()) {
                        onSend(messageText.text)
                        messageText = TextFieldValue("")
                    }
                },
            )
        }

        AnimatedVisibility(
            visible = showEmojiPicker,
            enter = expandVertically(expandFrom = Alignment.Top) + slideInVertically { it } + fadeIn(),
            exit = shrinkVertically(shrinkTowards = Alignment.Top) + slideOutVertically { it } + fadeOut(),
        ) {
            EmojiPickerPanel(
                onEmojiSelected = { emoji ->
                    val newText = messageText.text.replaceRange(
                        messageText.selection.start,
                        messageText.selection.end,
                        emoji,
                    )
                    val cursor = messageText.selection.start + emoji.length
                    messageText = TextFieldValue(newText, TextRange(cursor))
                },
            )
        }
    }
}

/** Focuses the text field, if it's there: a voice recording or preview takes its place, and
 * focusing a requester that isn't attached throws. */
internal fun FocusRequester.requestFocusIfShown() {
    runCatching { requestFocus() }
}

/** An `@query` being typed: [start] is the `@`, [end] the caret, [text] what follows the `@`. */
private data class MentionQuery(val start: Int, val end: Int, val text: String)

/**
 * The mention being typed at the caret, if any: an `@` at the start of the text or after
 * whitespace, followed by up to [MaxMentionQueryLength] characters with no line break, ending at
 * a collapsed caret. Spaces are allowed so a full name ("@Ann Le") keeps matching.
 */
private fun activeMentionQuery(value: TextFieldValue): MentionQuery? {
    val caret = value.selection.start
    if (value.selection.end != caret || caret == 0) return null
    val text = value.text
    val at = text.lastIndexOf('@', startIndex = caret - 1)
    if (at < 0 || caret - at - 1 > MaxMentionQueryLength) return null
    if (at > 0 && !text[at - 1].isWhitespace()) return null
    val query = text.substring(at + 1, caret)
    if (query.contains('\n') || query.startsWith(' ')) return null
    return MentionQuery(at, caret, query)
}
