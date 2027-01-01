package com.trackmate.app.ui.conversation

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.WavingHand
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.trackmate.app.R
import com.trackmate.app.domain.model.ChatMessage
import com.trackmate.app.ui.components.KeepScreenOn
import com.trackmate.app.ui.components.TmEmpty
import com.trackmate.app.ui.components.TmError
import com.trackmate.app.ui.components.TmLoading
import com.trackmate.app.ui.components.TmSnackbarHost
import com.trackmate.app.ui.theme.TmSpacing
import com.trackmate.app.ui.theme.TrackMateTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private val OlderPageSpinnerSize = 18.dp

/**
 * Chat tab — message list + composer. Pages older messages as the user nears the top, auto-
 * scrolls when a new tail message lands, supports swipe-to-reply, tap-to-reveal time + delivery
 * ticks (sent/delivered/seen fed by live SignalR events — see
 * `ConversationViewModel.observeLiveEvents`), long-press for the message actions sheet (react,
 * reply, reply in thread, copy, edit, delete), reactions and thread chips under bubbles, and
 * @mentions in groups, and voice messages (recorded in the composer, played in the bubble).
 * [onOpenThread] navigates to a message's thread.
 *
 * Owns its own insets: `imePadding` for the keyboard and the composer pads for gesture nav,
 * so the parent must not pad the bottom (ConversationScreen zeroes its Scaffold insets).
 */
@Composable
fun ChatTab(
    conversationId: String,
    isGroup: Boolean,
    onOpenThread: (ChatMessage) -> Unit,
    viewModel: ConversationViewModel = hiltViewModel(),
) {
    val colors = TrackMateTheme.colors
    val uiState by viewModel.uiState.collectAsState()
    val header by viewModel.headerState.collectAsState()
    val user by viewModel.user.collectAsState()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var didInitialScroll by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val copiedLabel = stringResource(R.string.chat_copied)
    var actionsFor by remember { mutableStateOf<ChatMessage?>(null) }
    val memberNames = remember(header.members) { header.members.associate { it.userId to it.name } }
    val voiceControls = rememberVoiceControls(uiState.messages)

    // Fire the older-page fetch a bit before the user actually hits the top — reversed list,
    // so "near the top" means near the end of the backing list (oldest loaded message).
    val shouldLoadOlder by remember {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = listState.layoutInfo.totalItemsCount
            total > 0 && lastVisible >= total - 5
        }
    }
    LaunchedEffect(shouldLoadOlder) {
        if (shouldLoadOlder) viewModel.loadOlder()
    }

    // Mark-as-read once, after the first page has loaded — a single fire-once call, no
    // repeat-on-scroll.
    LaunchedEffect(uiState.isLoading, uiState.messages.isEmpty()) {
        if (!didInitialScroll && !uiState.isLoading && uiState.messages.isNotEmpty()) {
            didInitialScroll = true
            viewModel.markAsRead()
        }
    }

    AutoScrollToNewTail(uiState.messages, uiState.currentUserId, listState)

    var revealedMessageId by remember { mutableStateOf<String?>(null) }
    val inputFocusRequester = remember { FocusRequester() }

    val phase = when {
        uiState.isLoading && uiState.messages.isEmpty() -> ChatPhase.Loading
        uiState.error != null && uiState.messages.isEmpty() -> ChatPhase.Error
        uiState.messages.isEmpty() -> ChatPhase.Empty
        else -> ChatPhase.Content
    }

    actionsFor?.let { target ->
        MessageActionsSheet(
            message = target,
            isMine = target.isMine(uiState.currentUserId),
            currentUserId = uiState.currentUserId,
            onDismiss = { actionsFor = null },
            onReact = { emoji -> viewModel.toggleReaction(target, emoji) },
            onReply = {
                viewModel.setReplyTarget(target)
                inputFocusRequester.requestFocusIfShown()
            },
            onReplyInThread = { onOpenThread(target) },
            onCopy = { text -> copyToClipboard(text, clipboard, scope, snackbarHostState, copiedLabel) },
            onEdit = { viewModel.startEdit(target) },
            onDelete = { viewModel.deleteMessage(target) },
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .imePadding(),
    ) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AnimatedContent(
                targetState = phase,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "chatState",
                modifier = Modifier.fillMaxSize(),
            ) { state ->
                when (state) {
                    ChatPhase.Loading -> TmLoading()
                    ChatPhase.Error -> TmError(
                        onRetry = viewModel::loadInitial,
                        message = stringResource(R.string.chat_load_failed),
                    )
                    ChatPhase.Empty -> TmEmpty(
                        icon = Icons.Outlined.WavingHand,
                        title = stringResource(R.string.chat_empty_title),
                        body = stringResource(R.string.chat_empty_body),
                    )
                    ChatPhase.Content -> MessageList(
                        messages = uiState.messages,
                        currentUserId = uiState.currentUserId,
                        peerLastReadMessageOrder = uiState.peerLastReadMessageOrder,
                        isGroup = isGroup,
                        listState = listState,
                        loadingOlder = uiState.loadingOlder,
                        myName = user?.displayName,
                        myPhotoUrl = header.myPhotoUrl,
                        senderAvatars = header.senderAvatars,
                        dmPhotoUrl = header.peerPhotoUrl,
                        memberNames = memberNames,
                        revealedMessageId = revealedMessageId,
                        onToggleReveal = { id -> revealedMessageId = if (revealedMessageId == id) null else id },
                        onRetryFailed = viewModel::retryFailedMessage,
                        onSwipeReply = { message ->
                            viewModel.setReplyTarget(message)
                            // Focus + raise the keyboard the instant a swipe-to-reply triggers.
                            inputFocusRequester.requestFocusIfShown()
                        },
                        onLongPress = { message -> actionsFor = message },
                        onToggleReaction = viewModel::toggleReaction,
                        onOpenThread = onOpenThread,
                        voiceControls = voiceControls,
                    )
                }
            }
            KeepScreenOn(voiceControls.isPlaying)
            TmSnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = TmSpacing.gutter),
            )
        }

        ChatComposer(
            replyingTo = uiState.replyingTo,
            editingMessage = uiState.editingMessage,
            currentUserId = uiState.currentUserId,
            sending = uiState.sending,
            mentionCandidates = header.members,
            focusRequester = inputFocusRequester,
            onCancelReply = viewModel::cancelReply,
            onCancelEdit = viewModel::cancelEdit,
            onSend = viewModel::sendMessage,
            onSendVoice = viewModel::sendVoice,
        )
    }
}

private enum class ChatPhase { Loading, Error, Empty, Content }

internal fun copyToClipboard(
    text: String,
    clipboard: androidx.compose.ui.platform.ClipboardManager,
    scope: CoroutineScope,
    snackbarHostState: SnackbarHostState,
    copiedLabel: String,
) {
    clipboard.setText(AnnotatedString(text))
    // Android 13+ shows its own clipboard confirmation; don't double it.
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(copiedLabel)
        }
    }
}

/**
 * Auto-scroll to bottom (index 0, reverseLayout) when the tail message actually changes in
 * state — covers own send, SignalR incoming, and outbox-flush swap alike, since all three
 * funnel through the message list. Keyed on the tail id rather than fired at send-tap time,
 * so it reacts to the message landing rather than racing ahead of it. Skips the initial page
 * load (previousLastId == null) — the list already opens at index 0. Always jumps for the
 * user's own message; for others, only if already near the bottom, so reading old history
 * isn't interrupted by an incoming message.
 */
@Composable
internal fun AutoScrollToNewTail(messages: List<ChatMessage>, currentUserId: String?, listState: LazyListState) {
    var lastMessageId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(messages.lastOrNull()?.id) {
        val newLastId = messages.lastOrNull()?.id
        val previousLastId = lastMessageId
        lastMessageId = newLastId
        if (newLastId == null || newLastId == previousLastId || previousLastId == null) return@LaunchedEffect

        val isOwnMessage = messages.last().senderId == currentUserId
        val isNearBottom = listState.firstVisibleItemIndex <= 1
        if (isOwnMessage || isNearBottom) {
            listState.animateScrollToItem(0)
        }
    }
}

/**
 * Reversed-layout message list — newest at the bottom (`reverseLayout = true`), oldest at the
 * top. [messages] is chronological ascending; rendered in reverse order to satisfy
 * `reverseLayout`. The own-avatar column is dropped entirely when there's neither a display name
 * nor a photo for the current user, rather than drawing a meaningless initial. Shared by the
 * chat tab and the thread screen: [onOpenThread] null hides thread chips, and [header] (drawn at
 * the visual top, above the oldest message) is where the thread screen puts its root message.
 */
@Composable
internal fun MessageList(
    messages: List<ChatMessage>,
    currentUserId: String?,
    peerLastReadMessageOrder: Int?,
    isGroup: Boolean,
    listState: LazyListState,
    loadingOlder: Boolean,
    myName: String?,
    myPhotoUrl: String?,
    senderAvatars: Map<String, String?>,
    dmPhotoUrl: String?,
    memberNames: Map<String, String>,
    revealedMessageId: String?,
    onToggleReveal: (String) -> Unit,
    onRetryFailed: (ChatMessage) -> Unit,
    onSwipeReply: (ChatMessage) -> Unit,
    onLongPress: (ChatMessage) -> Unit,
    onToggleReaction: (ChatMessage, String) -> Unit,
    onOpenThread: ((ChatMessage) -> Unit)?,
    voiceControls: VoiceControls,
    modifier: Modifier = Modifier,
    header: (LazyListScope.() -> Unit)? = null,
) {
    val colors = TrackMateTheme.colors
    val chronological = messages
    val displayOrder = chronological.asReversed()
    val youLabel = stringResource(R.string.chat_you)
    val showOwnAvatar = !myName.isNullOrBlank() || !myPhotoUrl.isNullOrBlank()

    LazyColumn(
        state = listState,
        reverseLayout = true,
        // Reverse layout: `top` is the visual top (above the oldest message), `bottom` sits just
        // above the composer.
        contentPadding = PaddingValues(
            start = TmSpacing.md,
            top = TmSpacing.md,
            end = TmSpacing.md,
            bottom = TmSpacing.lg,
        ),
        modifier = modifier.fillMaxSize(),
    ) {
        itemsIndexed(displayOrder, key = { _, item -> item.id }) { displayIndex, message ->
            val chronoIndex = chronological.size - 1 - displayIndex
            val showDayDivider = chronoIndex == 0 ||
                !sameDay(chronological[chronoIndex - 1].sentAt, message.sentAt)
            val isMe = message.senderId == currentUserId
            val isFirstInRun = chronoIndex == 0 || chronological[chronoIndex - 1].senderId != message.senderId
            val isLastInRun = chronoIndex == chronological.size - 1 ||
                chronological[chronoIndex + 1].senderId != message.senderId
            val isLastMessageOverall = chronoIndex == chronological.size - 1
            val isRevealed = message.id == revealedMessageId
            val status = if (isMe) statusFor(message, peerLastReadMessageOrder, isGroup) else null
            // A failed send always shows its marker so the retry affordance is discoverable.
            val showTicks = isMe && !message.isDeleted && (
                isRevealed ||
                    (revealedMessageId == null && isLastMessageOverall) ||
                    status == MsgStatus.FAILED
                )
            val photoUrl = if (isMe) myPhotoUrl else senderAvatars[message.senderId] ?: dmPhotoUrl

            Column {
                if (showDayDivider) DateDivider(message.sentAt)

                if (message.isSystem) {
                    SystemMessageRow(text = message.text.orEmpty())
                } else {
                    SwipeToReplyRow(
                        onReply = { if (message.isActionable) onSwipeReply(message) },
                    ) {
                        MessageRow(
                            message = message,
                            isMe = isMe,
                            senderLabel = if (isMe) youLabel else message.senderName,
                            showSenderLabel = isFirstInRun,
                            isLastInRun = isLastInRun,
                            avatarName = if (isMe) myName else message.senderName,
                            photoUrl = photoUrl,
                            showAvatarColumn = !isMe || showOwnAvatar,
                            status = status,
                            showTicks = showTicks,
                            showTime = isRevealed,
                            currentUserId = currentUserId,
                            memberNames = memberNames,
                            isListened = isListened(message, currentUserId, isGroup, memberNames.keys),
                            voiceControls = voiceControls,
                            onTap = {
                                if (status == MsgStatus.FAILED) onRetryFailed(message) else onToggleReveal(message.id)
                            },
                            onLongPress = { onLongPress(message) },
                            onReply = { onSwipeReply(message) },
                            onToggleReaction = { emoji -> onToggleReaction(message, emoji) },
                            onOpenThread = onOpenThread?.let { open -> { open(message) } },
                        )
                    }
                }
            }
        }
        if (loadingOlder) {
            item(key = "loadingOlder") {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(TmSpacing.md),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(OlderPageSpinnerSize),
                        strokeWidth = 2.dp,
                        color = colors.chatAccent,
                    )
                }
            }
        }
        header?.invoke(this)
    }
}
