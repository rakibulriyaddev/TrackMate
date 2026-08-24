package com.trackmate.app.ui.conversation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.trackmate.app.core.util.GeoUtils
import com.trackmate.app.data.realtime.ChatHubClient
import com.trackmate.app.data.repository.ChatOutboxRepository
import com.trackmate.app.data.repository.ChatRepository
import com.trackmate.app.data.repository.ConversationListCache
import com.trackmate.app.data.repository.SocialRepository
import com.trackmate.app.data.repository.pendingMessageId
import com.trackmate.app.data.repository.toDomainMessage
import com.trackmate.app.domain.model.AuthUser
import com.trackmate.app.domain.model.ChatMessage
import com.trackmate.app.ui.ActiveConversationTracker
import com.trackmate.app.ui.auth.AuthStateHolder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.Instant
import javax.inject.Inject

/**
 * Chat sub-state for a single conversation. Mirrors `chat_tab.dart` + `chat_messages_provider.dart`
 * combined, now including Phase 5's SignalR live updates and offline outbox. [messages] is
 * chronological (oldest first), matching the Dart provider's contract.
 */
data class ChatUiState(
    val isLoading: Boolean = true,
    val messages: List<ChatMessage> = emptyList(),
    val hasMore: Boolean = true,
    val loadingOlder: Boolean = false,
    val error: Throwable? = null,
    /** True while a `sendMessage` POST is in flight. No optimistic local insert on the happy
     * path — only a network failure (see [ConversationViewModel.sendMessage]) inserts an
     * `isPending` placeholder and falls back to [ChatOutboxRepository], matching
     * `chat_tab.dart::_sendMessage`. */
    val sending: Boolean = false,
    /** Set when a send fails outright for a reason other than connectivity (no outbox fallback
     * applies) — shown as a transient error, cleared by [ConversationViewModel.clearSendError]. */
    val sendError: String? = null,
    /** The message the user swiped on, pending send as a reply — null means no reply in
     * progress, shown as a preview bar above the input (mirrors `_replyTarget` in chat_tab.dart). */
    val replyingTo: ChatMessage? = null,
    val currentUserId: String? = null,
    /** DM peer's last-read message order, kept fresh by live `MessagesRead` events — null until
     * the first such event arrives this session (mirrors the Dart UI's "no seen tick yet"
     * starting state; there's no REST fetch for this, only the live signal). Only meaningful
     * for DMs — [ChatTab] ignores it for groups. */
    val peerLastReadMessageOrder: Int? = null,
)

/**
 * App-bar header state — mirrors `conversation_screen.dart`'s `_AppBarTitle` inputs:
 * DM peer photo + "active now"/distance status (from a 30s-polled `getDmLocation`), or a
 * group's member count (from a single `getGroup` fetch, no polling needed for a count).
 */
data class ConversationHeaderState(
    val isGroup: Boolean = false,
    val memberCount: Int = 0,
    val peerPhotoUrl: String? = null,
    val peerIsActive: Boolean? = null,
    val distanceLabel: String? = null,
    /** The signed-in user's own avatar — shown next to their own messages in ChatTab, mirrors
     * chat_tab.dart's `widget.myPhotoUrl`. */
    val myPhotoUrl: String? = null,
    /** Per-sender avatar URLs — for a group, every member's photo; for a DM, just the peer's
     * (also available via [peerPhotoUrl], duplicated here so ChatTab has one lookup map for
     * both cases, mirroring chat_tab.dart's `widget.senderAvatars` + `dmPhotoUrl` fallback). */
    val senderAvatars: Map<String, String?> = emptyMap(),
)

/**
 * Ports `chat_tab.dart`'s data/state logic for a single conversation, including Phase 5's live
 * SignalR wiring: appends `NewMessage` events, ACKs them back to the sender, tracks
 * `MessagesRead`/`MessageDelivered` for tick state, and falls back to [chatOutboxRepository] on
 * a network-failure send instead of just surfacing an error. `conversationId` comes from the
 * nav-graph arg of the same name (see `MainActivity`'s `conversation/{conversationId}...`
 * route), auto-bound by Hilt's `SavedStateHandle` support.
 */
@HiltViewModel
class ConversationViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val chatRepository: ChatRepository,
    private val chatHubClient: ChatHubClient,
    private val chatOutboxRepository: ChatOutboxRepository,
    private val socialRepository: SocialRepository,
    private val activeConversationTracker: ActiveConversationTracker,
    private val authStateHolder: AuthStateHolder,
    private val conversationListCache: ConversationListCache,
) : ViewModel() {

    val conversationId: String = savedStateHandle.get<String>("conversationId").orEmpty()
    private val isGroup: Boolean = savedStateHandle.get<Boolean>("isGroup") ?: false
    private val groupId: String = savedStateHandle.get<String>("groupId").orEmpty()
    private val navTitle: String = savedStateHandle.get<String>("title") ?: "Conversation"

    /** Mirrors the Dart router's redirect guard forcing this screen closed when auth is lost
     * mid-session (e.g. a refresh-token failure) — see [com.trackmate.app.ui.conversation
     * .ConversationScreen]'s `onLoggedOut`. */
    val user: StateFlow<AuthUser?> = authStateHolder.user

    /**
     * Prefers the live [ConversationListCache] entry over the nav-time [navTitle] snapshot —
     * mirrors `conversation_screen.dart`'s `_resolvedItem`/`_title` getters, which fixed a real
     * prior bug (title staying frozen at its nav-time value, e.g. hardcoded to "Conversation"
     * right after the Add Conversation flow, since the nav-arg snapshot never updates on its
     * own). Falls back to [navTitle] only when the cache isn't loaded yet or doesn't have this
     * conversation (brand new, or notification-tap navigation with only the conversation ID).
     */
    val resolvedTitle: StateFlow<String> = conversationListCache.state
        .map { state -> state.data?.firstOrNull { it.conversationId == conversationId }?.title ?: navTitle }
        .stateIn(viewModelScope, SharingStarted.Eagerly, navTitle)

    private val _uiState = MutableStateFlow(ChatUiState(currentUserId = authStateHolder.user.value?.userId))
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private val _headerState = MutableStateFlow(ConversationHeaderState(isGroup = isGroup))
    val headerState: StateFlow<ConversationHeaderState> = _headerState.asStateFlow()

    private var nextCursor: Int? = null
    private var loadingOlderGuard = false

    init {
        loadInitial()
        activeConversationTracker.set(conversationId)
        observeLiveEvents()
        observeHeader()
    }

    /**
     * Mirrors `conversation_screen.dart`'s `initState`/`_fetchDmLocation`: for a DM, polls
     * `getDmLocation` every 30s (first fetch immediate) to derive the peer's photo/active-dot/
     * distance shown next to the title. For a group, member count only needs a single fetch —
     * the Dart source re-derives it from a live `_groupProvider`, but the count itself doesn't
     * need live polling the way a DM's distance/active status does.
     */
    private fun observeHeader() {
        viewModelScope.launch {
            val myUserId = authStateHolder.user.value?.userId
            if (isGroup) {
                if (groupId.isEmpty()) return@launch
                runCatching { socialRepository.getGroup(groupId) }
                    .onSuccess { group ->
                        _headerState.update {
                            it.copy(
                                memberCount = group.members.size,
                                myPhotoUrl = group.members.firstOrNull { m -> m.userId == myUserId }?.photoUrl,
                                senderAvatars = group.members.associate { m -> m.userId to m.photoUrl },
                            )
                        }
                    }
                return@launch
            }
            while (isActive) {
                runCatching { socialRepository.getDmLocation(conversationId) }
                    .onSuccess { members ->
                        val me = members.firstOrNull { it.userId == myUserId }
                        val peer = members.firstOrNull { it.userId != myUserId }
                        val distanceLabel = if (me?.hasLocation == true && peer?.hasLocation == true) {
                            val meters = GeoUtils.haversineMeters(
                                me.location!!.latitude, me.location!!.longitude,
                                peer.location!!.latitude, peer.location!!.longitude,
                            )
                            GeoUtils.formatDistanceStatus(meters, isActive = peer.isActive, updatedAt = peer.location?.updatedAt)
                        } else {
                            null
                        }
                        _headerState.update {
                            it.copy(
                                peerPhotoUrl = peer?.photoUrl,
                                peerIsActive = peer?.isActive,
                                distanceLabel = distanceLabel,
                                myPhotoUrl = me?.photoUrl,
                                senderAvatars = peer?.let { p -> mapOf(p.userId to p.photoUrl) }.orEmpty(),
                            )
                        }
                    }
                delay(DM_LOCATION_POLL_MS)
            }
        }
    }

    /**
     * Wires up the three hub events plus the outbox's send-completion signal, each filtered to
     * this conversation. Mirrors `chat_tab.dart`'s stream subscriptions in spirit (there, one
     * subscription per Riverpod provider set up at screen-build time).
     */
    private fun observeLiveEvents() {
        chatHubClient.newMessages
            .filter { it.conversationId == conversationId }
            .onEach { dto ->
                val message = dto.toDomainMessage()
                var appended = false
                _uiState.update { state ->
                    if (state.messages.any { it.id == message.id }) {
                        state
                    } else {
                        appended = true
                        state.copy(messages = state.messages + message)
                    }
                }
                // Ack live receipt so the sender's tick flips to "delivered" — only for
                // messages actually new to us and not our own (mirrors chat_tab.dart, which
                // only acks incoming messages from other users).
                val currentUserId = _uiState.value.currentUserId
                if (appended && message.senderId != currentUserId) {
                    chatHubClient.ackDelivered(conversationId, message.id, message.senderId)
                }
            }
            .launchIn(viewModelScope)

        // Groups stay sent-only — one member's read position isn't "seen by everyone", so live
        // seen/delivered updates are only wired for DMs. Mirrors chat_tab.dart, which likewise
        // only subscribes to these two streams `if (!widget.isGroup)`.
        if (!isGroup) {
            chatHubClient.messagesRead
                .filter { it.conversationId == conversationId }
                .onEach { event ->
                    _uiState.update { it.copy(peerLastReadMessageOrder = event.lastReadMessageOrder) }
                }
                .launchIn(viewModelScope)

            chatHubClient.messageDelivered
                .filter { it.conversationId == conversationId }
                .onEach { event ->
                    _uiState.update { state ->
                        state.copy(
                            messages = state.messages.map { message ->
                                if (message.id == event.messageId && message.deliveredTo.isEmpty()) {
                                    message.copy(deliveredTo = listOf(LIVE_DELIVERED_MARKER))
                                } else {
                                    message
                                }
                            },
                        )
                    }
                }
                .launchIn(viewModelScope)
        }

        // Swaps an outbox-queued placeholder for the real server message once it finally sends —
        // filtered by which of *our* pending placeholders (if any) this event's localId matches,
        // so one shared app-scoped outbox can safely feed every open ConversationViewModel.
        chatOutboxRepository.sentEvents
            .onEach { (localId, real) ->
                _uiState.update { state ->
                    if (state.messages.none { it.id == localId }) {
                        state
                    } else {
                        state.copy(messages = state.messages.map { if (it.id == localId) real else it })
                    }
                }
            }
            .launchIn(viewModelScope)
    }

    override fun onCleared() {
        activeConversationTracker.clear(conversationId)
        super.onCleared()
    }

    fun loadInitial() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            runCatching { chatRepository.getMessages(conversationId) }
                .onSuccess { page ->
                    nextCursor = page.nextCursor
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            messages = page.messages,
                            hasMore = page.hasMore,
                            currentUserId = authStateHolder.user.value?.userId,
                        )
                    }
                }
                .onFailure { e -> _uiState.update { it.copy(isLoading = false, error = e) } }
        }
    }

    /** Fetches the next older page and prepends it. No-op if already loading or no more pages. */
    fun loadOlder() {
        if (loadingOlderGuard || !_uiState.value.hasMore) return
        val current = _uiState.value.messages
        if (current.isEmpty()) return

        loadingOlderGuard = true
        _uiState.update { it.copy(loadingOlder = true) }
        viewModelScope.launch {
            runCatching { chatRepository.getMessages(conversationId, beforeOrder = nextCursor) }
                .onSuccess { page ->
                    nextCursor = page.nextCursor
                    val existingIds = _uiState.value.messages.map { it.id }.toSet()
                    val fresh = page.messages.filter { it.id !in existingIds }
                    _uiState.update {
                        it.copy(
                            hasMore = page.hasMore,
                            loadingOlder = false,
                            messages = if (fresh.isEmpty()) it.messages else fresh + it.messages,
                        )
                    }
                }
                .onFailure {
                    // Secondary UI detail — keep the current list, just stop the spinner.
                    _uiState.update { it.copy(loadingOlder = false) }
                }
            loadingOlderGuard = false
        }
    }

    fun setReplyTarget(message: ChatMessage) {
        _uiState.update { it.copy(replyingTo = message) }
    }

    fun cancelReply() {
        _uiState.update { it.copy(replyingTo = null) }
    }

    fun clearSendError() {
        _uiState.update { it.copy(sendError = null) }
    }

    /**
     * Sends [text] (trimmed; no-op if blank), optionally as a reply to [replyingTo]. Happy path
     * mirrors `chat_tab.dart::_sendMessage`: no optimistic local insert, wait for the server
     * response, then append the real message. On a connectivity failure ([IOException] —
     * Retrofit's signal for "the request never reached the server", same distinction the Dart
     * client makes on its `DioException` type) this instead inserts an `isPending` placeholder
     * and hands the send to [chatOutboxRepository], which retries it once connectivity or the
     * hub comes back — [observeLiveEvents] swaps the placeholder for the real message when that
     * succeeds. Any other failure (4xx/5xx that *did* reach the server) has no outbox story —
     * same as the Dart client — and just surfaces [ChatUiState.sendError].
     */
    fun sendMessage(text: String) {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return
        val replyTarget = _uiState.value.replyingTo
        val replyToMessageId = replyTarget?.id
        val currentUserId = _uiState.value.currentUserId

        _uiState.update { it.copy(sending = true, replyingTo = null, sendError = null) }
        viewModelScope.launch {
            runCatching { chatRepository.sendMessage(conversationId, trimmed, replyToMessageId) }
                .onSuccess { message ->
                    _uiState.update { state ->
                        if (state.messages.any { it.id == message.id }) {
                            state.copy(sending = false)
                        } else {
                            state.copy(sending = false, messages = state.messages + message)
                        }
                    }
                }
                .onFailure { e ->
                    if (e is IOException) {
                        val localId = pendingMessageId()
                        val placeholder = ChatMessage(
                            id = localId,
                            conversationId = conversationId,
                            senderId = currentUserId.orEmpty(),
                            senderName = "You",
                            order = ChatMessage.PENDING_SORT_ORDER,
                            text = trimmed,
                            sentAt = Instant.now(),
                            replyToMessageId = replyToMessageId,
                            replyToMessageContent = replyTarget?.text,
                            isPending = true,
                        )
                        _uiState.update { it.copy(sending = false, messages = it.messages + placeholder) }
                        chatOutboxRepository.enqueue(localId, conversationId, trimmed, replyToMessageId)
                    } else {
                        _uiState.update { it.copy(sending = false, sendError = e.message ?: "Failed to send message") }
                    }
                }
        }
    }

    /** Fire-and-forget, matching `chat_tab.dart::_markAsRead` — failures are ignored silently. */
    fun markAsRead() {
        viewModelScope.launch {
            runCatching { chatRepository.markAsRead(conversationId) }
        }
    }

    companion object {
        /** Sentinel written into [ChatMessage.deliveredTo] on a live `MessageDelivered` event —
         * that event only carries a messageId/conversationId, not the acking recipient's own
         * id, so there's no real userId to record; only non-emptiness is ever read (see
         * `ChatTab.kt`'s `statusFor`), so any non-empty placeholder value is sufficient. */
        private const val LIVE_DELIVERED_MARKER = "_live_"

        /** Matches `conversation_screen.dart`'s `Timer.periodic(const Duration(seconds: 30))`. */
        private const val DM_LOCATION_POLL_MS = 30_000L
    }
}
