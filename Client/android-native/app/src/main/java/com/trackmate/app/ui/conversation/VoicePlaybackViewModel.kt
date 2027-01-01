package com.trackmate.app.ui.conversation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.trackmate.app.core.audio.VoiceFileStore
import com.trackmate.app.core.audio.VoicePlaybackState
import com.trackmate.app.core.audio.VoicePlayer
import com.trackmate.app.data.realtime.ChatHubClient
import com.trackmate.app.data.repository.ChatRepository
import com.trackmate.app.domain.model.ChatMessage
import com.trackmate.app.ui.auth.AuthStateHolder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

/**
 * Connects voice bubbles to the app-wide [VoicePlayer], for both the chat and the thread screen:
 * finds the audio, reports "listened" to the sender, and cleans up after a deleted message.
 */
@HiltViewModel
class VoicePlaybackViewModel @Inject constructor(
    private val player: VoicePlayer,
    private val files: VoiceFileStore,
    private val chatRepository: ChatRepository,
    private val authStateHolder: AuthStateHolder,
    chatHubClient: ChatHubClient,
) : ViewModel() {

    val state: StateFlow<VoicePlaybackState> = player.state
    val finished: SharedFlow<String> = player.finished

    /** What this screen started last, so leaving it only stops its own audio. */
    private var startedKey: String? = null

    init {
        chatHubClient.messageUpdated
            .filter { it.isDeleted }
            .onEach { deleted ->
                player.stopIf(deleted.clientMessageId ?: deleted.id)
                files.removeCached(deleted.id)
            }
            .launchIn(viewModelScope)
    }

    fun toggle(message: ChatMessage) {
        startedKey = message.playbackKey
        player.toggle(message.playbackKey, { audioOf(message) }, { reportPlayed(message) })
    }

    fun seek(message: ChatMessage, fraction: Float) {
        startedKey = message.playbackKey
        player.seek(message.playbackKey, fraction, { audioOf(message) }, { reportPlayed(message) })
    }

    fun cycleSpeed() = player.cycleSpeed()

    private suspend fun audioOf(message: ChatMessage): File =
        message.voice?.localPath?.let(::File)?.takeIf { it.exists() }
            ?: files.fetch(message.conversationId, message.id)

    private fun reportPlayed(message: ChatMessage) {
        val me = authStateHolder.user.value?.userId ?: return
        if (message.isMine(me) || me in message.voice?.playedBy.orEmpty()) return
        // Best-effort: if this fails, the next play reports it.
        viewModelScope.launch { runCatching { chatRepository.markVoicePlayed(message.conversationId, message.id) } }
    }

    override fun onCleared() {
        player.stopIf(startedKey)
        super.onCleared()
    }
}
