package com.trackmate.app.ui.thread

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.navigation.compose.hiltViewModel
import com.trackmate.app.R
import com.trackmate.app.domain.model.ChatMessage
import com.trackmate.app.ui.components.KeepScreenOn
import com.trackmate.app.ui.components.TmError
import com.trackmate.app.ui.components.TmLoading
import com.trackmate.app.ui.components.TmSnackbarHost
import com.trackmate.app.ui.components.TmTopBar
import com.trackmate.app.ui.conversation.AutoScrollToNewTail
import com.trackmate.app.ui.conversation.ChatComposer
import com.trackmate.app.ui.conversation.MessageActionsSheet
import com.trackmate.app.ui.conversation.MessageList
import com.trackmate.app.ui.conversation.MessageRow
import com.trackmate.app.ui.conversation.copyToClipboard
import com.trackmate.app.ui.conversation.isListened
import com.trackmate.app.ui.conversation.rememberVoiceControls
import com.trackmate.app.ui.conversation.requestFocusIfShown
import com.trackmate.app.ui.theme.TmSize
import com.trackmate.app.ui.theme.TmSpacing
import com.trackmate.app.ui.theme.TrackMateTheme

/**
 * Google Chat-style thread view: the root message at the top, its replies below, and the shared
 * [ChatComposer] (quote-reply, @mentions, edit) posting into the thread. Long-press opens the
 * same actions sheet as the main chat, minus "Reply in thread".
 */
@Composable
fun ThreadScreen(
    conversationTitle: String,
    isGroup: Boolean,
    onBack: () -> Unit,
    onLoggedOut: () -> Unit,
    viewModel: ThreadViewModel = hiltViewModel(),
) {
    val colors = TrackMateTheme.colors
    val state by viewModel.uiState.collectAsState()
    val user by viewModel.user.collectAsState()
    LaunchedEffect(user) { if (user == null) onLoggedOut() }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val copiedLabel = stringResource(R.string.chat_copied)
    val inputFocusRequester = remember { FocusRequester() }
    var actionsFor by remember { mutableStateOf<ChatMessage?>(null) }
    var revealedMessageId by remember { mutableStateOf<String?>(null) }
    val memberNames = remember(state.members) { state.members.associate { it.userId to it.name } }
    val youLabel = stringResource(R.string.chat_you)
    val voiceControls = rememberVoiceControls(state.replies)

    val shouldLoadOlder by remember {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = listState.layoutInfo.totalItemsCount
            total > 0 && lastVisible >= total - 5
        }
    }
    LaunchedEffect(shouldLoadOlder) { if (shouldLoadOlder) viewModel.loadOlder() }
    AutoScrollToNewTail(state.replies, state.currentUserId, listState)

    actionsFor?.let { target ->
        MessageActionsSheet(
            message = target,
            isMine = target.isMine(state.currentUserId),
            currentUserId = state.currentUserId,
            onDismiss = { actionsFor = null },
            onReact = { emoji -> viewModel.toggleReaction(target, emoji) },
            onReply = {
                viewModel.setReplyTarget(target)
                inputFocusRequester.requestFocusIfShown()
            },
            onReplyInThread = null,
            onCopy = { text -> copyToClipboard(text, clipboard, scope, snackbarHostState, copiedLabel) },
            onEdit = { viewModel.startEdit(target) },
            onDelete = { viewModel.deleteMessage(target) },
        )
    }

    Scaffold(
        containerColor = colors.bg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TmTopBar(
                title = stringResource(R.string.thread_title),
                subtitle = conversationTitle,
                onBack = onBack,
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding(),
        ) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val root = state.root
                when {
                    root == null && state.isLoading -> TmLoading()
                    root == null -> TmError(
                        onRetry = viewModel::load,
                        message = stringResource(R.string.thread_load_failed),
                    )
                    else -> MessageList(
                        messages = state.replies,
                        currentUserId = state.currentUserId,
                        // Read watermarks are main-stream orders; they say nothing about thread replies.
                        peerLastReadMessageOrder = null,
                        isGroup = isGroup,
                        listState = listState,
                        loadingOlder = state.loadingOlder,
                        myName = user?.displayName,
                        myPhotoUrl = state.myPhotoUrl,
                        senderAvatars = state.senderAvatars,
                        dmPhotoUrl = null,
                        memberNames = memberNames,
                        revealedMessageId = revealedMessageId,
                        onToggleReveal = { id -> revealedMessageId = if (revealedMessageId == id) null else id },
                        onRetryFailed = viewModel::retryFailedMessage,
                        onSwipeReply = { message ->
                            viewModel.setReplyTarget(message)
                            inputFocusRequester.requestFocusIfShown()
                        },
                        onLongPress = { message -> actionsFor = message },
                        onToggleReaction = viewModel::toggleReaction,
                        onOpenThread = null,
                        voiceControls = voiceControls,
                        // Reverse layout: items emitted later sit higher, so the divider comes
                        // first and the root last (very top).
                        header = {
                            if (state.replies.isEmpty() && !state.isLoading) {
                                item(key = "threadEmpty") {
                                    Text(
                                        stringResource(R.string.thread_empty_body),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth().padding(TmSpacing.lg),
                                    )
                                }
                            }
                            item(key = "threadRootDivider") {
                                HorizontalDivider(
                                    color = colors.border,
                                    thickness = TmSize.hairline,
                                    modifier = Modifier.padding(vertical = TmSpacing.sm),
                                )
                            }
                            item(key = "threadRoot") {
                                val isMe = root.senderId == state.currentUserId
                                MessageRow(
                                    message = root,
                                    isMe = isMe,
                                    senderLabel = if (isMe) youLabel else root.senderName,
                                    showSenderLabel = true,
                                    isLastInRun = true,
                                    avatarName = if (isMe) user?.displayName else root.senderName,
                                    photoUrl = if (isMe) state.myPhotoUrl else state.senderAvatars[root.senderId],
                                    showAvatarColumn = true,
                                    status = null,
                                    showTicks = false,
                                    showTime = true,
                                    currentUserId = state.currentUserId,
                                    memberNames = memberNames,
                                    isListened = isListened(root, state.currentUserId, isGroup, memberNames.keys),
                                    voiceControls = voiceControls,
                                    onTap = {},
                                    onLongPress = { actionsFor = root },
                                    onReply = { viewModel.setReplyTarget(root) },
                                    onToggleReaction = { emoji -> viewModel.toggleReaction(root, emoji) },
                                    onOpenThread = null,
                                )
                            }
                        },
                    )
                }
                KeepScreenOn(voiceControls.isPlaying)
                TmSnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = TmSpacing.gutter),
                )
            }

            ChatComposer(
                replyingTo = state.replyingTo,
                editingMessage = state.editingMessage,
                currentUserId = state.currentUserId,
                sending = state.sending,
                mentionCandidates = state.members,
                focusRequester = inputFocusRequester,
                onCancelReply = viewModel::cancelReply,
                onCancelEdit = viewModel::cancelEdit,
                onSend = viewModel::sendMessage,
                onSendVoice = viewModel::sendVoice,
            )
        }
    }
}
