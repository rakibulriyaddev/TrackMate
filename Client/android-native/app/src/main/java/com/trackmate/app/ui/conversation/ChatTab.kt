package com.trackmate.app.ui.conversation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Reply
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImagePainter
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import com.trackmate.app.domain.model.ChatMessage
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

// ─────────────────────────────────────────────
//  Design tokens — mirrors chat_tab.dart's `_C`/`_T` as closely as Compose allows
// ─────────────────────────────────────────────
private object ChatColors {
    val background = Color(0xFFF3F8EC)
    val surface = Color(0xFFFFFFFF)
    val divider = Color(0xFFE3EFD3)
    val border = Color(0xFFE3EFD3)
    val textPrimary = Color(0xFF173404)
    val textSecondary = Color(0xFF3B6D11)
    val textTertiary = Color(0xFF639922)
    val avatarBg = Color(0xFFEAF3DE)
    val avatarGradientStart = Color(0xFF97C459)
    val avatarGradientEnd = Color(0xFF639922)
    val bubbleGradientStart = Color(0xFF97C459)
    val bubbleGradientEnd = Color(0xFF639922)
    val myBubbleText = Color(0xFFFFFFFF)
    val theirBubble = Color(0xFFFFFFFF)
    val theirBubbleText = Color(0xFF173404)
    val inputBg = Color(0xFFFFFFFF)
    val sendBtn = Color(0xFF3B6D11)
    val iconSubtle = Color(0xFF639922)
    val seenTick = Color(0xFF3897F0)
    val shadow = Color(0x14173404)
}

private val bubbleGradient = Brush.linearGradient(
    listOf(ChatColors.bubbleGradientStart, ChatColors.bubbleGradientEnd),
)
private val avatarGradient = Brush.linearGradient(
    listOf(ChatColors.avatarGradientStart, ChatColors.avatarGradientEnd),
)

/** Outgoing-message delivery state — derived client-side, never persisted per-message. */
private enum class MsgStatus { PENDING, FAILED, SENT, DELIVERED, SEEN }

private fun statusFor(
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

/**
 * Chat tab — message list + input bar. Ports `chat_tab.dart`: pagination via scroll-to-top,
 * swipe-to-reply, reply preview bar, avatars, tap-to-reveal ticks, and sent/delivered/seen ticks
 * fed by live SignalR events (`ConversationViewModel.observeLiveEvents` —
 * [ChatUiState.peerLastReadMessageOrder] for the seen tick, `deliveredTo` for the delivered
 * tick). Includes an emoji picker (see [EmojiPickerPanel]) — a curated common-emoji set rather
 * than a literal port of the Dart client's `emoji_picker_flutter` package (full skin-tone/search/
 * exhaustive-Unicode-database parity would mean pulling in an equivalent third-party dependency
 * for a side panel, not really a "fix the mismatch" change), but functionally equivalent: browse
 * by category, tap to insert at the cursor.
 */
@Composable
fun ChatTab(
    conversationId: String,
    isGroup: Boolean,
    viewModel: ConversationViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val header by viewModel.headerState.collectAsState()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var messageText by remember { mutableStateOf(TextFieldValue("")) }
    var didInitialScroll by remember { mutableStateOf(false) }
    var showEmojiPicker by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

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

    // Mark-as-read once, after the first page has loaded — mirrors chat_tab.dart's
    // `_markAsRead()` call inside its post-frame callback after initial scroll settles.
    // No debounce/repeat-on-scroll in the Dart source; this is a single fire-once call.
    LaunchedEffect(uiState.isLoading, uiState.messages.isEmpty()) {
        if (!didInitialScroll && !uiState.isLoading && uiState.messages.isNotEmpty()) {
            didInitialScroll = true
            viewModel.markAsRead()
        }
    }

    // Auto-scroll to bottom (index 0, reverseLayout) when the tail message actually changes in
    // state — covers own send, SignalR incoming, and outbox-flush swap alike, since all three
    // funnel through uiState.messages. Keyed on the tail id rather than fired at send-tap time,
    // so it reacts to the message landing rather than racing ahead of it. Skips the initial page
    // load (previousLastId == null) — the list already opens at index 0. Always jumps for the
    // user's own message; for others, only if already near the bottom, so reading old history
    // isn't interrupted by an incoming message.
    var lastMessageId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(uiState.messages.lastOrNull()?.id) {
        val newLastId = uiState.messages.lastOrNull()?.id
        val previousLastId = lastMessageId
        lastMessageId = newLastId
        if (newLastId == null || newLastId == previousLastId || previousLastId == null) return@LaunchedEffect

        val isOwnMessage = uiState.messages.last().senderId == uiState.currentUserId
        val isNearBottom = listState.firstVisibleItemIndex <= 1
        if (isOwnMessage || isNearBottom) {
            listState.animateScrollToItem(0)
        }
    }

    // Non-network send failures have no local handling — mirrors chat_tab.dart's `_sendMessage`
    // exactly ("Error SnackBar is shown by the global error interceptor"): once
    // GlobalErrorInterceptor exists, this same failure already surfaces there.

    var revealedMessageId by remember { mutableStateOf<String?>(null) }
    val inputFocusRequester = remember { FocusRequester() }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().background(ChatColors.background).imePadding()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    uiState.isLoading && uiState.messages.isEmpty() -> CenteredProgress()
                    uiState.error != null && uiState.messages.isEmpty() -> ChatErrorState(onRetry = viewModel::loadInitial)
                    uiState.messages.isEmpty() -> EmptyState()
                    else -> MessageList(
                        messages = uiState.messages,
                        currentUserId = uiState.currentUserId,
                        peerLastReadMessageOrder = uiState.peerLastReadMessageOrder,
                        isGroup = isGroup,
                        listState = listState,
                        loadingOlder = uiState.loadingOlder,
                        myPhotoUrl = header.myPhotoUrl,
                        senderAvatars = header.senderAvatars,
                        dmPhotoUrl = header.peerPhotoUrl,
                        revealedMessageId = revealedMessageId,
                        onToggleTicks = { id -> revealedMessageId = if (revealedMessageId == id) null else id },
                        onRetryFailed = viewModel::retryFailedMessage,
                        onSwipeReply = { message ->
                            viewModel.setReplyTarget(message)
                            // Mirrors chat_tab.dart's `_setReplyTarget`, which focuses + raises
                            // the keyboard the instant a swipe-to-reply is triggered.
                            inputFocusRequester.requestFocus()
                        },
                    )
                }
            }

            uiState.replyingTo?.let { target ->
                ReplyPreviewBar(
                    senderName = if (target.senderId == uiState.currentUserId) "You" else target.senderName,
                    text = target.text.orEmpty(),
                    onCancel = viewModel::cancelReply,
                )
            }

            InputBar(
                text = messageText,
                onTextChange = { messageText = it },
                sending = uiState.sending,
                focusRequester = inputFocusRequester,
                showEmojiPicker = showEmojiPicker,
                onToggleEmojiPicker = {
                    if (showEmojiPicker) {
                        showEmojiPicker = false
                    } else {
                        // Mirrors Dart's FocusScope.unfocus() when opening the panel — the emoji
                        // panel and the system keyboard are mutually exclusive, never both up.
                        focusManager.clearFocus()
                        showEmojiPicker = true
                    }
                },
                onFieldFocused = { if (showEmojiPicker) showEmojiPicker = false },
                onSend = {
                    if (messageText.text.isNotBlank()) {
                        viewModel.sendMessage(messageText.text)
                        messageText = TextFieldValue("")
                    }
                },
            )
            if (showEmojiPicker) {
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
}

@Composable
private fun CenteredProgress() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color(0xFFAAAAAA), strokeWidth = 1.5.dp)
    }
}

@Composable
private fun ChatErrorState(onRetry: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Rounded.WifiOff, contentDescription = null, tint = ChatColors.textTertiary, modifier = Modifier.size(32.dp))
            Spacer(Modifier.height(12.dp))
            Text("Could not load messages", color = Color(0xFF888888), fontSize = 13.sp)
            Spacer(Modifier.height(10.dp))
            Text(
                "Try again",
                color = ChatColors.textPrimary,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier.clickable(onClick = onRetry),
            )
        }
    }
}

@Composable
private fun EmptyState() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier.size(52.dp).clip(CircleShape).background(ChatColors.avatarBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = null, tint = ChatColors.iconSubtle, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.height(14.dp))
            Text("No messages yet", color = ChatColors.textSecondary, fontWeight = FontWeight.Medium, fontSize = 14.sp)
            Spacer(Modifier.height(4.dp))
            Text("Say hello 👋", color = ChatColors.textTertiary, fontSize = 12.sp)
        }
    }
}

private val dayFormatter = DateTimeFormatter.ofPattern("d/M/yyyy")

private fun dayLabel(instant: Instant): String {
    val zoned = instant.atZone(ZoneId.systemDefault())
    val now = java.time.ZonedDateTime.now()
    val today = now.toLocalDate()
    val yesterday = today.minusDays(1)
    return when (zoned.toLocalDate()) {
        today -> "Today"
        yesterday -> "Yesterday"
        else -> zoned.format(dayFormatter)
    }
}

private fun sameDay(a: Instant, b: Instant): Boolean =
    a.atZone(ZoneId.systemDefault()).toLocalDate() == b.atZone(ZoneId.systemDefault()).toLocalDate()

/**
 * Reversed-layout message list — newest at the bottom (`reverseLayout = true`), oldest at the
 * top, matching `chat_tab.dart`'s `ListView.builder(reverse: true)`. `messages` passed in is
 * chronological ascending; rendered in reverse order here to satisfy `reverseLayout`.
 */
@Composable
private fun MessageList(
    messages: List<ChatMessage>,
    currentUserId: String?,
    peerLastReadMessageOrder: Int?,
    isGroup: Boolean,
    listState: LazyListState,
    loadingOlder: Boolean,
    myPhotoUrl: String?,
    senderAvatars: Map<String, String?>,
    dmPhotoUrl: String?,
    revealedMessageId: String?,
    onToggleTicks: (String) -> Unit,
    onRetryFailed: (ChatMessage) -> Unit,
    onSwipeReply: (ChatMessage) -> Unit,
) {
    val chronological = messages
    val displayOrder = chronological.asReversed()

    LazyColumn(
        state = listState,
        reverseLayout = true,
        // Matches chat_tab.dart's ListView padding (16, 20, 16, 12) — top/bottom order here is
        // (start, top, end, bottom); the *visual* top of a reverse:true list is the bottom of
        // this list's content, so "top" padding below is what shows near the oldest message.
        contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 20.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        itemsIndexed(displayOrder, key = { _, item -> item.id }) { displayIndex, message ->
            val chronoIndex = chronological.size - 1 - displayIndex
            val showTimestamp = chronoIndex == 0 ||
                !sameDay(chronological[chronoIndex - 1].sentAt, message.sentAt)
            val isMe = message.senderId == currentUserId
            val isFirstInRun = chronoIndex == 0 || chronological[chronoIndex - 1].senderId != message.senderId
            val isLastInRun = chronoIndex == chronological.size - 1 ||
                chronological[chronoIndex + 1].senderId != message.senderId
            val isLastMessageOverall = chronoIndex == chronological.size - 1
            val showTicks = isMe && (message.id == revealedMessageId || (revealedMessageId == null && isLastMessageOverall))
            val photoUrl = if (isMe) myPhotoUrl else senderAvatars[message.senderId] ?: dmPhotoUrl
            val status = if (isMe) statusFor(message, peerLastReadMessageOrder, isGroup) else null

            Column {
                if (showTimestamp) TimestampDivider(dayLabel(message.sentAt))

                if (message.isSystem) {
                    SystemMessageRow(text = message.text.orEmpty())
                } else {
                    SwipeToReplyRow(onReply = { onSwipeReply(message) }) {
                        MessageRow(
                            message = message,
                            isMe = isMe,
                            senderLabel = if (isMe) "You" else message.senderName,
                            showSenderLabel = isFirstInRun,
                            showAvatar = isLastInRun,
                            photoUrl = photoUrl,
                            senderId = message.senderId,
                            status = status,
                            showTicks = showTicks,
                            onTapBubble = if (isMe) ({
                                if (status == MsgStatus.FAILED) onRetryFailed(message) else onToggleTicks(message.id)
                            }) else null,
                        )
                    }
                }
            }
        }
        if (loadingOlder) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 1.5.dp)
                }
            }
        }
    }
}

@Composable
private fun TimestampDivider(label: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.material3.HorizontalDivider(modifier = Modifier.weight(1f), color = ChatColors.divider)
        Text(
            label,
            modifier = Modifier.padding(horizontal = 10.dp),
            color = ChatColors.textTertiary,
            fontSize = 10.sp,
        )
        androidx.compose.material3.HorizontalDivider(modifier = Modifier.weight(1f), color = ChatColors.divider)
    }
}

@Composable
private fun SystemMessageRow(text: String) {
    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 24.dp), contentAlignment = Alignment.Center) {
        Text(
            text,
            color = ChatColors.textTertiary,
            fontStyle = FontStyle.Italic,
            fontSize = 12.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

@Composable
private fun MessageRow(
    message: ChatMessage,
    isMe: Boolean,
    senderLabel: String,
    showSenderLabel: Boolean,
    showAvatar: Boolean,
    photoUrl: String?,
    senderId: String,
    status: MsgStatus?,
    showTicks: Boolean,
    onTapBubble: (() -> Unit)?,
) {
    val topPad = if (showSenderLabel) 10.dp else 2.dp
    Column(modifier = Modifier.fillMaxWidth().padding(top = topPad)) {
        if (showSenderLabel) {
            Text(
                senderLabel,
                color = ChatColors.textTertiary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .padding(bottom = 3.dp)
                    .let { if (isMe) it.padding(end = 36.dp).align(Alignment.End) else it.padding(start = 40.dp) },
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start,
            verticalAlignment = Alignment.Bottom,
        ) {
            if (!isMe) {
                AvatarSlot(username = senderId, photoUrl = photoUrl, show = showAvatar)
                Spacer(Modifier.width(8.dp))
            }
            Box(
                modifier = if (onTapBubble != null) Modifier.clickable(onClick = onTapBubble) else Modifier,
            ) {
                Bubble(
                    text = message.text.orEmpty(),
                    isMe = isMe,
                    isLastInRun = showAvatar,
                    replyPreviewText = message.replyToMessageContent,
                )
            }
            if (isMe) {
                Spacer(Modifier.width(8.dp))
                AvatarSlot(username = "me", photoUrl = photoUrl, show = showAvatar)
            }
        }
        if (isMe && showTicks && status != null) {
            Box(modifier = Modifier.fillMaxWidth().padding(top = 3.dp, end = 36.dp)) {
                Box(modifier = Modifier.align(Alignment.CenterEnd)) {
                    StatusTicks(status)
                }
            }
        }
    }
}

/** 28x28 gradient avatar with a photo (or initial fallback) — mirrors `_Avatar`/`_InitialFallback`.
 * Reserves the 28dp slot even when [show] is false, matching Dart's `SizedBox(width: 28)` so
 * mid-run messages still align under the avatar column above/below them. */
@Composable
private fun AvatarSlot(username: String, photoUrl: String?, show: Boolean) {
    Box(modifier = Modifier.size(28.dp)) {
        if (show) {
            Box(
                modifier = Modifier.size(28.dp).clip(CircleShape).background(avatarGradient),
                contentAlignment = Alignment.Center,
            ) {
                if (!photoUrl.isNullOrEmpty()) {
                    SubcomposeAsyncImage(
                        model = photoUrl,
                        contentDescription = null,
                        modifier = Modifier.size(28.dp).clip(CircleShape),
                    ) {
                        if (painter.state is AsyncImagePainter.State.Error) {
                            AvatarInitial(username)
                        } else {
                            SubcomposeAsyncImageContent()
                        }
                    }
                } else {
                    AvatarInitial(username)
                }
            }
        }
    }
}

@Composable
private fun AvatarInitial(username: String) {
    Text(
        if (username.isNotEmpty()) username[0].uppercaseChar().toString() else "?",
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
        color = Color.White,
    )
}

@Composable
private fun Bubble(text: String, isMe: Boolean, isLastInRun: Boolean, replyPreviewText: String?) {
    val shape = if (isMe) {
        RoundedCornerShape(
            topStart = 20.dp,
            topEnd = 20.dp,
            bottomStart = 20.dp,
            bottomEnd = if (isLastInRun) 6.dp else 20.dp,
        )
    } else {
        RoundedCornerShape(
            topStart = 20.dp,
            topEnd = 20.dp,
            bottomStart = if (isLastInRun) 6.dp else 20.dp,
            bottomEnd = 20.dp,
        )
    }
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp

    Box(
        modifier = Modifier
            .widthIn(max = screenWidth * 0.68f)
            .let {
                if (isMe) {
                    it.background(bubbleGradient, shape)
                } else {
                    it.shadow(2.dp, shape, ambientColor = ChatColors.shadow, spotColor = ChatColors.shadow)
                        .background(ChatColors.theirBubble, shape)
                }
            }
            .padding(horizontal = 14.dp, vertical = 9.dp),
    ) {
        Column {
            if (!replyPreviewText.isNullOrEmpty()) {
                val accentColor = if (isMe) Color.White.copy(alpha = 0.5f) else ChatColors.textTertiary
                Box(
                    modifier = Modifier
                        .padding(bottom = 6.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isMe) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.05f))
                        .drawBehind {
                            drawLine(
                                color = accentColor,
                                start = Offset(1.dp.toPx(), 0f),
                                end = Offset(1.dp.toPx(), size.height),
                                strokeWidth = 2.dp.toPx(),
                            )
                        }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    Text(
                        replyPreviewText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = if (isMe) Color.White.copy(alpha = 0.8f) else ChatColors.textSecondary,
                        fontSize = 12.sp,
                    )
                }
            }
            Text(
                text,
                color = if (isMe) ChatColors.myBubbleText else ChatColors.theirBubbleText,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                letterSpacing = 0.1.sp,
            )
        }
    }
}

@Composable
private fun StatusTicks(status: MsgStatus) {
    when (status) {
        MsgStatus.PENDING -> Icon(
            Icons.Filled.Schedule,
            contentDescription = "Sending",
            tint = ChatColors.textTertiary,
            modifier = Modifier.size(13.dp),
        )
        MsgStatus.FAILED -> Icon(
            Icons.Filled.Close,
            contentDescription = "Failed to send — tap to retry",
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(14.dp),
        )
        MsgStatus.SENT -> Icon(
            Icons.Filled.Check,
            contentDescription = "Sent",
            tint = ChatColors.textTertiary,
            modifier = Modifier.size(14.dp),
        )
        MsgStatus.DELIVERED -> Icon(
            Icons.Filled.DoneAll,
            contentDescription = "Delivered",
            tint = ChatColors.textTertiary,
            modifier = Modifier.size(14.dp),
        )
        MsgStatus.SEEN -> Icon(
            Icons.Filled.DoneAll,
            contentDescription = "Seen",
            tint = ChatColors.seenTick,
            modifier = Modifier.size(14.dp),
        )
    }
}

/**
 * Messenger-style rightward swipe-to-reply. Ports `_SwipeToReplyRow` from chat_tab.dart:
 * same 64px max drag / 48px trigger threshold (converted to dp), rightward-only, animates
 * back to rest after release, with a haptic tick the instant the trigger threshold is crossed.
 */
@Composable
private fun SwipeToReplyRow(onReply: () -> Unit, content: @Composable () -> Unit) {
    val maxDragDp = 64.dp
    val triggerDragDp = 48.dp
    val offsetX = remember { Animatable(0f) }
    var triggeredThisDrag by remember { mutableStateOf(false) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val maxDragPx = with(density) { maxDragDp.toPx() }
    val triggerDragPx = with(density) { triggerDragDp.toPx() }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { triggeredThisDrag = false },
                    onDragEnd = {
                        if (triggeredThisDrag) onReply()
                        scope.launch { offsetX.animateTo(0f, tween(180)) }
                    },
                    onDragCancel = { scope.launch { offsetX.animateTo(0f, tween(180)) } },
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
            Icons.Rounded.Reply,
            contentDescription = null,
            tint = ChatColors.iconSubtle,
            // Mirrors Dart's Opacity(opacity: (_offsetPx / _triggerDragPx).clamp(0,1)) — the
            // reply icon fades in as the drag approaches the trigger threshold, invisible at
            // rest. Pre-existing bug fixed here: it was previously always fully opaque.
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 6.dp)
                .size(20.dp)
                .alpha((offsetX.value / triggerDragPx).coerceIn(0f, 1f)),
        )
        Box(
            modifier = Modifier.offset { androidx.compose.ui.unit.IntOffset(offsetX.value.roundToInt(), 0) },
        ) {
            content()
        }
    }
}

@Composable
private fun ReplyPreviewBar(senderName: String, text: String, onCancel: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(ChatColors.surface)
            .drawBehind {
                drawLine(ChatColors.divider, Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
            }
            .padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(32.dp)
                .background(bubbleGradient, RoundedCornerShape(2.dp)),
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("Replying to $senderName", color = ChatColors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            Spacer(Modifier.height(2.dp))
            Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis, color = ChatColors.textTertiary, fontSize = 14.sp)
        }
        IconButton(onClick = onCancel) {
            Icon(Icons.Filled.Close, contentDescription = "Cancel reply", tint = ChatColors.iconSubtle)
        }
    }
}

@Composable
private fun InputBar(
    text: TextFieldValue,
    onTextChange: (TextFieldValue) -> Unit,
    sending: Boolean,
    focusRequester: FocusRequester,
    showEmojiPicker: Boolean,
    onToggleEmojiPicker: () -> Unit,
    onFieldFocused: () -> Unit,
    onSend: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(ChatColors.background)
            .drawBehind {
                drawLine(ChatColors.divider, Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
            }
            .padding(16.dp, 10.dp, 16.dp, 16.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        IconButton(onClick = onToggleEmojiPicker, modifier = Modifier.size(40.dp)) {
            Icon(
                if (showEmojiPicker) Icons.Outlined.Keyboard else Icons.Outlined.EmojiEmotions,
                contentDescription = "Toggle emoji picker",
                tint = ChatColors.sendBtn,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(10.dp))
        OutlinedTextField(
            value = text,
            onValueChange = onTextChange,
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester)
                // Tapping into the field while the emoji panel is open hands control back to the
                // keyboard — mirrors Dart's TextField.onTap closing the panel on focus.
                .onFocusChanged { if (it.isFocused) onFieldFocused() },
            placeholder = { Text("Message…", color = ChatColors.textTertiary) },
            textStyle = TextStyle(color = ChatColors.textPrimary, fontSize = 14.sp),
            shape = RoundedCornerShape(22.dp),
            maxLines = 5,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = ChatColors.inputBg,
                unfocusedContainerColor = ChatColors.inputBg,
                focusedBorderColor = ChatColors.border,
                unfocusedBorderColor = ChatColors.border,
                cursorColor = ChatColors.textPrimary,
            ),
            // imeAction = Send is required for KeyboardActions.onSend to actually fire from the
            // keyboard's own action button — without it the IME shows its default action instead
            // and the keyboard's send key silently does nothing.
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { onSend() }),
        )
        Spacer(Modifier.width(10.dp))
        val hasText = text.text.isNotBlank()
        val alpha by androidx.compose.animation.core.animateFloatAsState(
            targetValue = if (hasText) 1f else 0.35f,
            animationSpec = tween(180),
            label = "sendBtnAlpha",
        )
        Surface(
            shape = CircleShape,
            color = if (hasText) Color.Unspecified else ChatColors.avatarBg,
            modifier = Modifier
                .size(40.dp)
                .alpha(alpha)
                .let { if (hasText) it.background(bubbleGradient, CircleShape) else it },
        ) {
            IconButton(onClick = onSend, enabled = hasText && !sending) {
                if (sending) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 1.5.dp, color = Color.White)
                } else {
                    Icon(
                        Icons.Rounded.ArrowForward,
                        contentDescription = "Send",
                        tint = if (hasText) Color.White else ChatColors.iconSubtle,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

// ─────────────────────────────────────────────
//  Emoji Picker
// ─────────────────────────────────────────────
private data class EmojiCategory(val label: String, val emojis: List<String>)

/** Curated common-emoji set, not a literal Unicode-database port — see [ChatTab]'s doc comment. */
private val emojiCategories = listOf(
    EmojiCategory(
        "😀",
        listOf(
            "😀", "😃", "😄", "😁", "😆", "😅", "😂", "🤣", "😊", "😇", "🙂", "🙃", "😉", "😌", "😍",
            "🥰", "😘", "😗", "😙", "😚", "😋", "😛", "😝", "😜", "🤪", "🤨", "🧐", "🤓", "😎", "🥳", "😏",
            "😒",
        ),
    ),
    EmojiCategory(
        "👋",
        listOf(
            "👋", "🤚", "🖐️", "✋", "🖖", "👌", "🤌", "🤏", "✌️", "🤞", "🤟", "🤘", "🤙", "👈", "👉",
            "👆", "👇", "☝️", "👍", "👎", "✊", "👊", "🤛", "🤜", "👏", "🙌", "👐", "🤲", "🙏", "✍️", "💪",
            "🦵",
        ),
    ),
    EmojiCategory(
        "🐶",
        listOf(
            "🐶", "🐱", "🐭", "🐹", "🐰", "🦊", "🐻", "🐼", "🐨", "🐯", "🦁", "🐮", "🐷", "🐸", "🐵",
            "🙈", "🙉", "🙊", "🐔", "🐧", "🐦", "🐤", "🦆", "🦅", "🦉", "🦇", "🐺", "🐗", "🐴", "🦄", "🐝",
            "🐛",
        ),
    ),
    EmojiCategory(
        "🍏",
        listOf(
            "🍏", "🍎", "🍐", "🍊", "🍋", "🍌", "🍉", "🍇", "🍓", "🍈", "🍒", "🍑", "🥭", "🍍", "🥥",
            "🍅", "🍆", "🥑", "🥦", "🥬", "🥒", "🌽", "🥕", "🧄", "🧅", "🥔", "🍠", "🥐", "🍞", "🥖", "🥨",
        ),
    ),
    EmojiCategory(
        "⚽",
        listOf(
            "⚽", "🏀", "🏈", "⚾", "🎾", "🏐", "🏉", "🎱", "🏓", "🏸", "🥊", "🥋", "⛳", "🏹", "🎣",
            "🤿", "🎽", "🎿", "⛷️", "🏂", "🏋️", "🤼", "🤸", "⛹️", "🤺", "🤾", "🏇", "🏊", "🚴", "🚵", "🎯",
        ),
    ),
    EmojiCategory(
        "🚗",
        listOf(
            "🚗", "🚕", "🚙", "🚌", "🚎", "🏎️", "🚓", "🚑", "🚒", "🚐", "🚚", "🚛", "🚜", "🛵", "🏍️",
            "🚲", "🛴", "🚨", "🚔", "🚍", "🚘", "🚖", "✈️", "🛩️", "🛫", "🛬", "💺", "🚀", "🛸", "🚁", "⛵",
        ),
    ),
    EmojiCategory(
        "⌚",
        listOf(
            "⌚", "📱", "💻", "⌨️", "🖥️", "🖨️", "🖱️", "🕹️", "💽", "💾", "💿", "📀", "📷", "📸", "📹",
            "🎥", "📞", "☎️", "📟", "📠", "📺", "📻", "🎙️", "🎚️", "🎛️", "⏱️", "⏲️", "⏰", "🕰️", "⌛", "⏳",
            "📡",
        ),
    ),
    EmojiCategory(
        "❤️",
        listOf(
            "❤️", "🧡", "💛", "💚", "💙", "💜", "🖤", "🤍", "🤎", "💔", "❣️", "💕", "💞", "💓", "💗",
            "💖", "💘", "💝", "💟", "☮️", "✝️", "☪️", "🕉️", "☸️", "✡️", "🔯", "🕎", "☯️", "☦️", "🛐", "♈",
        ),
    ),
)

/**
 * Mirrors chat_tab.dart's `EmojiPicker` slot: a fixed 280dp panel below the input bar, category
 * tabs (here, the category's own first emoji doubles as its tab glyph — a common emoji-picker
 * convention) over a scrollable grid that inserts at the text field's cursor on tap.
 */
@Composable
private fun EmojiPickerPanel(onEmojiSelected: (String) -> Unit) {
    var selectedCategory by remember { mutableIntStateOf(0) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(280.dp)
            .background(ChatColors.surface),
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)) {
            emojiCategories.forEachIndexed { index, category ->
                val selected = index == selectedCategory
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(1f)
                        .clip(CircleShape)
                        .background(if (selected) ChatColors.avatarBg else Color.Transparent)
                        .clickable(onClick = { selectedCategory = index }),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(category.label, fontSize = 18.sp)
                }
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(8),
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
        ) {
            items(emojiCategories[selectedCategory].emojis) { emoji ->
                Box(
                    modifier = Modifier
                        .aspectRatio(1f)
                        .clickable(onClick = { onEmojiSelected(emoji) }),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(emoji, fontSize = 22.sp)
                }
            }
        }
    }
}
