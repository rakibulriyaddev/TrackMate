package com.trackmate.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.trackmate.app.data.repository.ConversationListCache
import com.trackmate.app.data.repository.SocialRepository
import com.trackmate.app.domain.model.AuthUser
import com.trackmate.app.domain.model.Conversation
import com.trackmate.app.ui.auth.AuthStateHolder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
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
 * Real Home screen ViewModel — mirrors the Dart client's `home_screen.dart`, which only ever
 * watches `conversationListProvider`; groups/nearby-users have their own providers in
 * `social_data_provider.dart` but Home itself never reads them (they're consumed by Add
 * Conversation/Group Manage instead), so this doesn't fetch them either. The actual
 * load/refresh/live-SignalR-update logic now lives in [ConversationListCache] (shared with
 * [com.trackmate.app.ui.conversation.ConversationViewModel]'s live title resolution) — this
 * ViewModel just starts it and maps its state into Home's own [HomeUiState] shape.
 */
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val authStateHolder: AuthStateHolder,
    private val socialRepository: SocialRepository,
    private val conversationListCache: ConversationListCache,
) : ViewModel() {
    val user: StateFlow<AuthUser?> = authStateHolder.user

    val uiState: StateFlow<HomeUiState> = conversationListCache.state
        .map { HomeUiState(conversations = SectionState(it.isLoading, it.data, it.error)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    init {
        conversationListCache.start()
    }

    /** Matches the Dart screen's pull-to-refresh (`ref.invalidate(conversationListProvider)`). */
    fun refresh() {
        conversationListCache.refresh()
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
            if (result.isSuccess) conversationListCache.refresh()
            onResult(result.map { })
        }
    }
}
