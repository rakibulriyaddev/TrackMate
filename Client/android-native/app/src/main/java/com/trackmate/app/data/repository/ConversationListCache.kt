package com.trackmate.app.data.repository

import com.trackmate.app.data.realtime.ChatHubClient
import com.trackmate.app.domain.model.Conversation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

data class ConversationListState(
    val isLoading: Boolean = true,
    val data: List<Conversation>? = null,
    val error: Throwable? = null,
)

/**
 * App-scoped, live-kept-fresh conversation list — mirrors the Dart client's
 * `conversationListProvider` (a cached Riverpod provider any screen can `ref.watch()` and get the
 * same live instance of), which is what lets `conversation_screen.dart`'s `_resolvedItem` show the
 * conversation list's current title/photo instead of the stale nav-time snapshot (the exact fix
 * for a real prior bug: "DM title hardcoded to Conversation after Add Conversation flow").
 * Previously this cache didn't exist — [com.trackmate.app.ui.home.HomeViewModel] loaded/refreshed
 * its own private copy, so [com.trackmate.app.ui.conversation.ConversationViewModel] had nothing
 * live to resolve a title against.
 */
@Singleton
class ConversationListCache @Inject constructor(
    private val socialRepository: SocialRepository,
    private val chatHubClient: ChatHubClient,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var started = false

    private val _state = MutableStateFlow(ConversationListState())
    val state: StateFlow<ConversationListState> = _state.asStateFlow()

    /** Idempotent — safe to call from every screen that needs the list; only the first call
     * kicks off the initial fetch + live SignalR subscriptions. */
    fun start() {
        if (started) return
        started = true
        refresh()

        // A live NewMessage or MessagesRead event reloads the list so unread badges/last-message
        // previews/titles update while sitting on any screen, not just on the next manual refresh
        // — mirrors the Dart client's home_screen.dart SignalR subscriptions.
        // Thread replies don't touch the conversation's preview/unread counts — skip them.
        chatHubClient.newMessages.filter { it.threadRootId == null }.onEach { refresh() }.launchIn(scope)
        chatHubClient.messagesRead.onEach { refresh() }.launchIn(scope)
        // An edit or delete may have changed the last-message preview; reactions and thread
        // summaries can't, so those are skipped to avoid a refetch per tap.
        chatHubClient.messageUpdated
            .filter { it.threadRootId == null && (it.isDeleted || it.editedAt != null) }
            .onEach { refresh() }
            .launchIn(scope)

        // A hub reconnect (after a drop) carries no backlog of its own — any NewMessage/
        // MessagesRead broadcast during the outage was simply never received. Refresh on
        // reconnect too, so unread counts/previews catch up instead of staying stale until the
        // next unrelated live event or manual pull-to-refresh.
        chatHubClient.reconnected.onEach { refresh() }.launchIn(scope)
    }

    fun refresh() {
        scope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            runCatching { socialRepository.getConversations() }
                .onSuccess { list -> _state.update { ConversationListState(isLoading = false, data = list) } }
                .onFailure { e -> _state.update { it.copy(isLoading = false, error = e) } }
        }
    }
}
