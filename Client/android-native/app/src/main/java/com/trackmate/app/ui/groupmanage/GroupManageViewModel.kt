package com.trackmate.app.ui.groupmanage

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.trackmate.app.R
import com.trackmate.app.data.repository.SocialRepository
import com.trackmate.app.domain.model.Friend
import com.trackmate.app.domain.model.GroupMember
import com.trackmate.app.domain.model.GroupRole
import com.trackmate.app.ui.auth.AuthStateHolder
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Mirrors the combined state of `group_manage_screen.dart`'s `_GroupManageScreenState` + `_AddMembersSheetState`. */
data class GroupManageUiState(
    val isLoading: Boolean = true,
    val members: List<GroupMember> = emptyList(),
    val error: Throwable? = null,
    val currentUserId: String? = null,
    /** userId of a role-change/remove currently in flight, so its row can show a spinner. */
    val pendingUserId: String? = null,
    val actionError: String? = null,
    // ── Add-members sheet state ──
    val memberSearchQuery: String = "",
    val memberSearchLoading: Boolean = false,
    val memberSearchResults: List<Friend> = emptyList(),
    val selectedNewMembers: List<Friend> = emptyList(),
    val isAddingMembers: Boolean = false,
) {
    val canManage: Boolean
        get() = members.firstOrNull { it.userId == currentUserId }?.role == GroupRole.ADMIN
}

/**
 * Ports `group_manage_screen.dart` — member list, add/remove, role change. `groupId` comes from
 * the nav-graph arg of the same name (see `MainActivity`'s `group/{groupId}/manage` route),
 * auto-bound by Hilt's `SavedStateHandle` support.
 */
@HiltViewModel
class GroupManageViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val socialRepository: SocialRepository,
    private val authStateHolder: AuthStateHolder,
    @ApplicationContext private val appContext: Context,
) : ViewModel() {

    val groupId: String = savedStateHandle.get<String>("groupId").orEmpty()

    private val _uiState = MutableStateFlow(GroupManageUiState())
    val uiState: StateFlow<GroupManageUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            runCatching { socialRepository.getGroupMembers(groupId) }
                .onSuccess { members ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            members = members,
                            currentUserId = authStateHolder.user.value?.userId,
                        )
                    }
                }
                .onFailure { e -> _uiState.update { it.copy(isLoading = false, error = e) } }
        }
    }

    // ── Add-members sheet — no debounce, matches the Dart sheet's direct onChanged call ──

    fun onMemberSearchQueryChanged(query: String) {
        _uiState.update { it.copy(memberSearchQuery = query) }
        if (query.isBlank()) {
            _uiState.update { it.copy(memberSearchResults = emptyList()) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(memberSearchLoading = true) }
            val existingIds = _uiState.value.members.map { it.userId }.toSet()
            val selectedIds = _uiState.value.selectedNewMembers.map { it.id }.toSet()
            runCatching { socialRepository.searchUsers(query.trim()) }
                .onSuccess { results ->
                    _uiState.update {
                        it.copy(
                            memberSearchResults = results.filter { r -> r.id !in existingIds && r.id !in selectedIds },
                            memberSearchLoading = false,
                        )
                    }
                }
                .onFailure {
                    _uiState.update { it.copy(memberSearchResults = emptyList(), memberSearchLoading = false) }
                }
        }
    }

    fun selectNewMember(friend: Friend) {
        _uiState.update {
            it.copy(
                selectedNewMembers = it.selectedNewMembers + friend,
                memberSearchResults = it.memberSearchResults.filterNot { r -> r.id == friend.id },
                memberSearchQuery = "",
            )
        }
    }

    fun deselectNewMember(friend: Friend) {
        _uiState.update { it.copy(selectedNewMembers = it.selectedNewMembers.filterNot { s -> s.id == friend.id }) }
    }

    /** Bulk-adds all currently selected users, reporting the count added via [onResult]. */
    fun confirmAddMembers(onResult: (Result<Int>) -> Unit) {
        val selected = _uiState.value.selectedNewMembers
        if (selected.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isAddingMembers = true) }
            val result = runCatching { socialRepository.bulkAddMembers(groupId, selected.map { it.id }) }
            result.onSuccess {
                _uiState.update {
                    it.copy(
                        isAddingMembers = false,
                        selectedNewMembers = emptyList(),
                        memberSearchResults = emptyList(),
                        memberSearchQuery = "",
                    )
                }
                load()
            }
            result.onFailure { _uiState.update { it.copy(isAddingMembers = false) } }
            onResult(result.map { selected.size })
        }
    }

    fun changeRole(userId: String, newRole: GroupRole) {
        viewModelScope.launch {
            _uiState.update { it.copy(pendingUserId = userId, actionError = null) }
            runCatching { socialRepository.updateMemberRole(groupId, userId, newRole) }
                .onSuccess { load() }
                .onFailure { _uiState.update { it.copy(actionError = appContext.getString(R.string.group_update_role_failed)) } }
            _uiState.update { it.copy(pendingUserId = null) }
        }
    }

    fun removeMember(userId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(pendingUserId = userId, actionError = null) }
            runCatching { socialRepository.removeMember(groupId, userId) }
                .onSuccess { load() }
                .onFailure { _uiState.update { it.copy(actionError = appContext.getString(R.string.group_remove_member_failed)) } }
            _uiState.update { it.copy(pendingUserId = null) }
        }
    }

    fun clearActionError() {
        _uiState.update { it.copy(actionError = null) }
    }
}
