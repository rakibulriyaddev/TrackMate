package com.trackmate.app.ui.thread

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.trackmate.app.core.audio.VoiceRecording
import com.trackmate.app.data.realtime.ChatHubClient
import com.trackmate.app.data.repository.ChatOutboxRepository
import com.trackmate.app.data.repository.ChatRepository
import com.trackmate.app.data.repository.SocialRepository
import com.trackmate.app.data.repository.pendingMessageId
import com.trackmate.app.data.repository.toDomainMessage
import com.trackmate.app.domain.model.AuthUser
import com.trackmate.app.domain.model.ChatMessage
import com.trackmate.app.domain.model.applyMessageUpdate
import com.trackmate.app.ui.auth.AuthStateHolder
import com.trackmate.app.ui.conversation.MentionCandidate
import com.trackmate.app.ui.conversation.extractMentions
import com.trackmate.app.ui.conversation.mergeIncoming
import com.trackmate.app.ui.conversation.mergeRefetched
import com.trackmate.app.ui.conversation.pendingVoiceMessage
import com.trackmate.app.ui.conversation.resolvePending
import com.trackmate.app.ui.conversation.toPendingVoice
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.Instant
import java.util.UUID
import javax.inject.Inject

/** State of one thread screen: the root message plus its replies (chronological). */
data class ThreadUiState(
    val isLoading: Boolean = true,
    val root: ChatMessage? = null,
    val replies: List<ChatMessage> = emptyList(),
    val hasMore: Boolean = false,
    val loadingOlder: Boolean = false,
    val error: Throwable? = null,
    val sending: Boolean = false,
    val replyingTo: ChatMessage? = null,
    val editingMessage: ChatMessage? = null,
    val currentUserId: String? = null,
    val myPhotoUrl: String? = null,
    val senderAvatars: Map<String, String?> = emptyMap(),
    /** Group members for @mentions; empty for DMs. */
    val members: List<MentionCandidate> = emptyList(),
)

/**
 * A Google Chat-style thread: the replies under one main-stream message. Same live wiring as
 * [com.trackmate.app.ui.conversation.ConversationViewModel] but scoped to [rootId] — live
 * `NewMessage`s with a matching `threadRootId`, `MessageUpdated` for the root and its replies,
 * and the shared offline outbox (sends carry `threadRootId`). Nav args: `conversationId`,
 * `rootId`, `isGroup`, `groupId`.
 */
@HiltViewModel
class ThreadViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val chatRepository: ChatRepository,
    private val chatHubClient: ChatHubClient,
    private val chatOutboxRepository: ChatOutboxRepository,
    private val socialRepository: SocialRepository,
    authStateHolder: AuthStateHolder,
) : ViewModel() {

    val conversationId: String = savedStateHandle.get<String>("conversationId").orEmpty()
    val rootId: String = savedStateHandle.get<String>("rootId").orEmpty()
    private val isGroup: Boolean = savedStateHandle.get<Boolean>("isGroup") ?: false
    private val groupId: String = savedStateHandle.get<String>("groupId").orEmpty()

    val user: StateFlow<AuthUser?> = authStateHolder.user

    private val _uiState = MutableStateFlow(ThreadUiState(currentUserId = authStateHolder.user.value?.userId))
    val uiState: StateFlow<ThreadUiState> = _uiState.asStateFlow()

    private var nextCursor: Int? = null
    private var loadingOlderGuard = false

    init {
        load()
        observeLiveEvents()
        loadParticipants()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            runCatching { chatRepository.getThread(conversationId, rootId) }
                .onSuccess { page ->
                    nextCursor = page.nextCursor
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            root = page.root,
                            replies = page.replies.sortedBy { m -> m.order },
                            hasMore = page.hasMore,
                        )
                    }
                }
                .onFailure { e -> _uiState.update { it.copy(isLoading = false, error = e) } }
        }
    }

    fun loadOlder() {
        if (loadingOlderGuard || !_uiState.value.hasMore || _uiState.value.replies.isEmpty()) return
        loadingOlderGuard = true
        _uiState.update { it.copy(loadingOlder = true) }
        viewModelScope.launch {
            runCatching { chatRepository.getThread(conversationId, rootId, beforeOrder = nextCursor) }
                .onSuccess { page ->
                    nextCursor = page.nextCursor
                    _uiState.update { state ->
                        val existing = state.replies.map { it.id }.toSet()
                        val fresh = page.replies.filter { it.id !in existing }
                        state.copy(
                            hasMore = page.hasMore,
                            loadingOlder = false,
                            replies = (fresh + state.replies).sortedBy { it.order },
                        )
                    }
                }
                .onFailure { _uiState.update { it.copy(loadingOlder = false) } }
            loadingOlderGuard = false
        }
    }

    /** Avatars and @mention candidates — one fetch, no polling (the thread doesn't show presence). */
    private fun loadParticipants() {
        viewModelScope.launch {
            val myUserId = _uiState.value.currentUserId
            if (isGroup && groupId.isNotEmpty()) {
                runCatching { socialRepository.getGroup(groupId) }.onSuccess { group ->
                    _uiState.update {
                        it.copy(
                            myPhotoUrl = group.members.firstOrNull { m -> m.userId == myUserId }?.photoUrl,
                            senderAvatars = group.members.associate { m -> m.userId to m.photoUrl },
                            members = group.members.map { m -> MentionCandidate(m.userId, m.name, m.photoUrl) },
                        )
                    }
                }
            } else if (!isGroup) {
                runCatching { socialRepository.getDmLocation(conversationId) }.onSuccess { members ->
                    _uiState.update {
                        it.copy(
                            myPhotoUrl = members.firstOrNull { m -> m.userId == myUserId }?.photoUrl,
                            senderAvatars = members.associate { m -> m.userId to m.photoUrl },
                        )
                    }
                }
            }
        }
    }

    private fun observeLiveEvents() {
        chatHubClient.newMessages
            .filter { it.conversationId == conversationId && it.threadRootId == rootId }
            .onEach { dto ->
                val message = dto.toDomainMessage()
                var appended = false
                _uiState.update { state ->
                    val merged = state.replies.mergeIncoming(message)
                    appended = merged.appended
                    state.copy(replies = merged.messages)
                }
                if (appended && message.senderId != _uiState.value.currentUserId) {
                    chatHubClient.ackDelivered(conversationId, message.id, message.senderId)
                }
            }
            .launchIn(viewModelScope)

        chatHubClient.messageUpdated
            .filter { it.conversationId == conversationId && (it.id == rootId || it.threadRootId == rootId) }
            .onEach { dto -> applyUpdate(dto.toDomainMessage()) }
            .launchIn(viewModelScope)

        chatOutboxRepository.sendFailed
            .onEach { localId ->
                _uiState.update { state ->
                    state.copy(
                        replies = state.replies.map {
                            if (it.id == localId) it.copy(isPending = false, isFailed = true) else it
                        },
                    )
                }
            }
            .launchIn(viewModelScope)

        chatOutboxRepository.sentEvents
            .onEach { (localId, real) ->
                _uiState.update { it.copy(replies = it.replies.resolvePending(localId, real)) }
            }
            .launchIn(viewModelScope)

        // No backlog after a dropped hub connection — re-fetch the newest page and merge by id.
        chatHubClient.reconnected
            .onEach {
                runCatching { chatRepository.getThread(conversationId, rootId) }.onSuccess { page ->
                    _uiState.update { it.copy(root = page.root, replies = it.replies.mergeRefetched(page.replies)) }
                }
            }
            .launchIn(viewModelScope)
    }

    fun setReplyTarget(message: ChatMessage) {
        if (!message.isActionable) return
        _uiState.update { it.copy(replyingTo = message, editingMessage = null) }
    }

    fun cancelReply() = _uiState.update { it.copy(replyingTo = null) }

    fun startEdit(message: ChatMessage) {
        if (!message.isActionable || message.voice != null || !message.isMine(_uiState.value.currentUserId)) return
        _uiState.update { it.copy(editingMessage = message, replyingTo = null) }
    }

    fun cancelEdit() = _uiState.update { it.copy(editingMessage = null) }

    fun deleteMessage(message: ChatMessage) {
        viewModelScope.launch {
            runCatching { chatRepository.deleteMessage(conversationId, message.id) }.onSuccess(::applyUpdate)
        }
    }

    fun toggleReaction(message: ChatMessage, emoji: String) {
        val userId = _uiState.value.currentUserId ?: return
        val add = message.reactions.none { it.emoji == emoji && userId in it.userIds }
        viewModelScope.launch {
            runCatching { chatRepository.setReaction(conversationId, message.id, emoji, add) }.onSuccess(::applyUpdate)
        }
    }

    /** Sends a thread reply, or saves the edit when the composer is in edit mode. Same
     * network-failure → outbox fallback as the main chat. */
    fun sendMessage(text: String) {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return
        val state = _uiState.value
        val mentions = extractMentions(trimmed, state.members, state.currentUserId)

        state.editingMessage?.let { target ->
            _uiState.update { it.copy(sending = true, editingMessage = null) }
            viewModelScope.launch {
                runCatching { chatRepository.editMessage(conversationId, target.id, trimmed, mentions) }
                    .onSuccess(::applyUpdate)
                _uiState.update { it.copy(sending = false) }
            }
            return
        }

        val replyTarget = state.replyingTo
        val clientMessageId = UUID.randomUUID().toString()
        _uiState.update { it.copy(sending = true, replyingTo = null) }
        viewModelScope.launch {
            runCatching {
                chatRepository.sendMessage(
                    conversationId, trimmed, replyTarget?.id, clientMessageId,
                    threadRootId = rootId, mentionedUserIds = mentions,
                )
            }
                .onSuccess { message ->
                    _uiState.update { s -> s.copy(sending = false, replies = s.replies.mergeIncoming(message).messages) }
                }
                .onFailure { e ->
                    if (e is IOException) {
                        val localId = pendingMessageId()
                        val placeholder = ChatMessage(
                            id = localId,
                            conversationId = conversationId,
                            senderId = state.currentUserId.orEmpty(),
                            senderName = "You",
                            order = ChatMessage.PENDING_SORT_ORDER,
                            text = trimmed,
                            sentAt = Instant.now(),
                            replyToMessageId = replyTarget?.id,
                            replyToMessageContent = replyTarget?.text,
                            isPending = true,
                            clientMessageId = clientMessageId,
                            mentionedUserIds = mentions,
                            threadRootId = rootId,
                        )
                        _uiState.update { it.copy(sending = false, replies = it.replies + placeholder) }
                        chatOutboxRepository.enqueue(
                            localId, conversationId, trimmed, replyTarget?.id, clientMessageId,
                            threadRootId = rootId, mentionedUserIds = mentions,
                        )
                    } else {
                        _uiState.update { it.copy(sending = false) }
                    }
                }
        }
    }

    /** Posts a voice message into the thread. Same outbox path as the main chat's. */
    fun sendVoice(recording: VoiceRecording) {
        val state = _uiState.value
        val message = pendingVoiceMessage(recording, conversationId, state.currentUserId, state.replyingTo, rootId)
        _uiState.update { it.copy(replyingTo = null, replies = it.replies + message) }
        enqueue(message)
    }

    private fun enqueue(message: ChatMessage) = chatOutboxRepository.enqueue(
        localId = message.id,
        conversationId = message.conversationId,
        text = message.text.orEmpty(),
        replyToMessageId = message.replyToMessageId,
        clientMessageId = message.clientMessageId ?: pendingMessageId(),
        threadRootId = rootId,
        mentionedUserIds = message.mentionedUserIds,
        voice = message.toPendingVoice(),
    )

    fun retryFailedMessage(message: ChatMessage) {
        if (!message.isFailed) return
        _uiState.update { state ->
            state.copy(replies = state.replies.map { if (it.id == message.id) it.copy(isFailed = false, isPending = true) else it })
        }
        enqueue(message)
    }

    private fun applyUpdate(updated: ChatMessage) {
        _uiState.update { state ->
            state.copy(
                root = if (updated.id == rootId) updated else state.root,
                replies = state.replies.applyMessageUpdate(updated),
                editingMessage = state.editingMessage?.takeUnless { updated.isDeleted && it.id == updated.id },
                replyingTo = state.replyingTo?.takeUnless { updated.isDeleted && it.id == updated.id },
            )
        }
    }
}
