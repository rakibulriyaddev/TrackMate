package com.trackmate.app.ui.addconversation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.trackmate.app.core.util.LocationAvailabilityMonitor
import com.trackmate.app.data.repository.SocialRepository
import com.trackmate.app.domain.model.Conversation
import com.trackmate.app.domain.model.Friend
import com.trackmate.app.domain.model.NearbyUser
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Mirrors the Dart client's `_AddConversationScreenState` fields 1:1. */
data class AddConversationUiState(
    val query: String = "",
    val isSearching: Boolean = false,
    val results: List<Friend> = emptyList(),
    val searchError: String? = null,
    val nearbyUsers: List<NearbyUser> = emptyList(),
    val startingDmForUserId: String? = null,
)

/**
 * Search + start-DM ViewModel for the Add Conversation screen — ports
 * `add_conversation_screen.dart`. Group creation is deliberately absent: in the Dart source it
 * is not part of this screen at all — it's a simple name-only bottom sheet reached from Home's
 * "New group" compose option (see `home_screen.dart`'s `_openCreateGroupDialog` /
 * `HomeViewModel.createGroup`), so it is ported there instead of being invented here.
 */
@HiltViewModel
class AddConversationViewModel @Inject constructor(
    private val socialRepository: SocialRepository,
    private val locationAvailabilityMonitor: LocationAvailabilityMonitor,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AddConversationUiState())
    val uiState: StateFlow<AddConversationUiState> = _uiState.asStateFlow()

    /** Mirrors the Dart screen's `locationAvailableNotifier` — gates the nearby banner/polling
     * and drives the "enable location" prompt. */
    val locationAvailable: StateFlow<Boolean> = locationAvailabilityMonitor.available

    private var searchJob: Job? = null
    private var nearbyJob: Job? = null

    init {
        startNearbyPolling()
    }

    /** Re-derives location availability after returning from the system location-settings
     * screen — mirrors Dart's `locationStatusMonitor.recheck()`. */
    fun recheckLocation() {
        locationAvailabilityMonitor.recheck()
    }

    /** Debounces 350ms before searching — matches the Dart screen's `Timer(350ms)`. */
    fun onQueryChanged(query: String) {
        _uiState.update { it.copy(query = query) }
        searchJob?.cancel()
        if (query.isBlank()) {
            _uiState.update { it.copy(results = emptyList(), searchError = null, isSearching = false) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(350)
            search(query.trim())
        }
    }

    private suspend fun search(query: String) {
        _uiState.update { it.copy(isSearching = true, searchError = null) }
        runCatching { socialRepository.searchUsers(query) }
            .onSuccess { results -> _uiState.update { it.copy(results = results, isSearching = false) } }
            .onFailure { _uiState.update { it.copy(searchError = "Search failed", isSearching = false) } }
    }

    /**
     * Polls nearby users every 30s while location is available — mirrors the Dart screen's
     * `_onLocationChanged`: `collectLatest` on [LocationAvailabilityMonitor.available] cancels
     * the previous poll loop (or lack thereof) the instant availability flips, same as Dart's
     * `Timer?` cancel/restart, and clears the list immediately when location goes unavailable
     * rather than leaving a stale nearby list showing. Failures are swallowed, same as the Dart
     * client's "secondary feature, fail silently" comment.
     */
    private fun startNearbyPolling() {
        nearbyJob?.cancel()
        nearbyJob = viewModelScope.launch {
            locationAvailabilityMonitor.available.collectLatest { available ->
                if (!available) {
                    _uiState.update { it.copy(nearbyUsers = emptyList()) }
                    return@collectLatest
                }
                while (isActive) {
                    runCatching { socialRepository.getNearbyUsers() }
                        .onSuccess { nearby -> _uiState.update { it.copy(nearbyUsers = nearby) } }
                    delay(30_000)
                }
            }
        }
    }

    /** Starts (or opens the existing) DM with [userId]; reports the created conversation via [onResult]. */
    fun startDm(userId: String, onResult: (Result<Conversation>) -> Unit) {
        if (_uiState.value.startingDmForUserId != null) return
        _uiState.update { it.copy(startingDmForUserId = userId) }
        viewModelScope.launch {
            val result = runCatching { socialRepository.startDm(userId) }
            _uiState.update { it.copy(startingDmForUserId = null) }
            onResult(result)
        }
    }

    override fun onCleared() {
        super.onCleared()
        nearbyJob?.cancel()
        searchJob?.cancel()
    }
}
