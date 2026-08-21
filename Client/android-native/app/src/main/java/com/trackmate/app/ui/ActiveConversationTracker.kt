package com.trackmate.app.ui

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Tracks the conversationId of whichever conversation screen is currently on-screen, so a
 * future push-notification handler (Phase 7) can skip showing a redundant local notification
 * for a chat the user already has open — the live SignalR message-append flow already covers
 * that case. Mirrors the Dart client's `ActiveConversationTracker` (a static field there,
 * app-scoped singleton here since Android has proper DI).
 *
 * Set/cleared by [com.trackmate.app.ui.conversation.ConversationViewModel]'s own lifecycle
 * (init / onCleared), which — being scoped to the nav-graph back-stack entry via
 * `hiltViewModel()` — closely tracks the conversation screen's own on/off-screen lifetime.
 */
@Singleton
class ActiveConversationTracker @Inject constructor() {
    private val _current = MutableStateFlow<String?>(null)
    val current: StateFlow<String?> = _current.asStateFlow()

    fun set(conversationId: String) {
        _current.value = conversationId
    }

    /** No-op unless [conversationId] is still the active one — guards against a race where an
     * old screen's cleanup fires after a different conversation has since become active (e.g.
     * a quick back-then-forward navigation). */
    fun clear(conversationId: String) {
        if (_current.value == conversationId) _current.value = null
    }
}
