package com.trackmate.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.trackmate.app.data.realtime.ChatHubClient
import com.trackmate.app.data.repository.SocialRepository
import com.trackmate.app.domain.model.AuthUser
import com.trackmate.app.domain.model.Conversation
import com.trackmate.app.ui.auth.AuthStateHolder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** One independently loading section of the Home screen — mirrors the Dart client's per-`FutureProvider` async split. */
data class SectionState<T>(
    val isLoading: Boolean = true,
    val data: T? = null,
    val error: Throwable? = null,
)

data class HomeUiState(
    val conversations: SectionState<List<Conversation>> = SectionState(),
)

/**
 * Real Home screen ViewModel — loads the unified conversation feed. Mirrors the Dart client's
 * `home_screen.dart`, which only ever watches `conversationListProvider`; groups/nearby-users
 * have their own providers in `social_data_provider.dart` but Home itself never reads them
 * (they're consumed by Add Conversation/Group Manage instead), so this doesn't fetch them either.
 */
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val authStateHolder: AuthStateHolder,
    private val socialRepository: SocialRepository,
    private val chatHubClient: ChatHubClient,
) : ViewModel() {
    val user: StateFlow<AuthUser?> = authStateHolder.user

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        refresh()

        // Mirrors the Dart client's home_screen.dart signalR subscriptions: a live NewMessage
        // or MessagesRead event reloads the conversation list so the unread badge updates while
        // sitting on Home, instead of only on the next ON_RESUME refetch.
        viewModelScope.launch {
            chatHubClient.newMessages.collect { loadConversations() }
        }
        viewModelScope.launch {
            chatHubClient.messagesRead.collect { loadConversations() }
        }
    }

    /** Matches the Dart screen's pull-to-refresh (`ref.invalidate(conversationListProvider)`). */
    fun refresh() {
        loadConversations()
    }

    private fun loadConversations() {
        viewModelScope.launch {
            _uiState.update { it.copy(conversations = it.conversations.copy(isLoading = true, error = null)) }
            runCatching { socialRepository.getConversations() }
                .onSuccess { list ->
                    _uiState.update { it.copy(conversations = SectionState(isLoading = false, data = list)) }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(conversations = it.conversations.copy(isLoading = false, error = e)) }
                }
        }
    }

    fun logout() {
        authStateHolder.signOut()
    }

    /**
     * Creates a name-only group — mirrors `home_screen.dart`'s `_createGroup` (no member picker
     * at creation time; members are added afterward via Group Manage). Refreshes the
     * conversation list on success so the new group shows up without a manual pull-to-refresh.
     */
    fun createGroup(name: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val result = runCatching { socialRepository.createGroup(name) }
            if (result.isSuccess) loadConversations()
            onResult(result.map { })
        }
    }
}
