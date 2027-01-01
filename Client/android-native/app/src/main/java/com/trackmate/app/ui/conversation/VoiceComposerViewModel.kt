package com.trackmate.app.ui.conversation

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.trackmate.app.core.audio.VoicePlaybackState
import com.trackmate.app.core.audio.VoicePlayer
import com.trackmate.app.core.audio.VoiceRecorder
import com.trackmate.app.core.audio.VoiceRecording
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What the voice part of the composer is doing. */
sealed interface VoiceComposerState {
    data object Idle : VoiceComposerState

    /** [locked]: hands-free, otherwise it lasts as long as the mic is held. [level] is 0–1. */
    data class Recording(val elapsedMs: Int, val level: Float, val locked: Boolean) : VoiceComposerState

    /** Finished but not sent. */
    data class Preview(val recording: VoiceRecording) : VoiceComposerState
}

/**
 * Records a voice message and holds it until it's sent or discarded. Used by [ChatComposer], so
 * the chat and thread screens each get their own. Nothing recorded is ever sent or thrown away
 * without the user asking: an interruption (limit reached, a call, leaving the app) ends in
 * [VoiceComposerState.Preview].
 */
@HiltViewModel
class VoiceComposerViewModel @Inject constructor(
    private val recorder: VoiceRecorder,
    private val player: VoicePlayer,
) : ViewModel() {

    private val _state = MutableStateFlow<VoiceComposerState>(VoiceComposerState.Idle)
    val state: StateFlow<VoiceComposerState> = _state.asStateFlow()

    /** For playing the preview — keyed by [previewKey]. */
    val playback: StateFlow<VoicePlaybackState> = player.state

    private var meterJob: Job? = null

    // Android mutes a backgrounded app's microphone, so the rest would be silence.
    private val backgroundObserver = object : DefaultLifecycleObserver {
        override fun onStop(owner: LifecycleOwner) = stopToPreview()
    }

    init {
        ProcessLifecycleOwner.get().lifecycle.addObserver(backgroundObserver)
    }

    /** False if the microphone couldn't be opened. Needs the RECORD_AUDIO permission. */
    fun start(locked: Boolean): Boolean {
        if (_state.value != VoiceComposerState.Idle) return false
        player.stop()
        if (!recorder.start(onInterrupted = ::stopToPreview)) return false
        _state.value = VoiceComposerState.Recording(0, 0f, locked)
        meterJob = viewModelScope.launch {
            while (isActive) {
                delay(SAMPLE_MS)
                val current = _state.value as? VoiceComposerState.Recording ?: break
                _state.value = current.copy(elapsedMs = recorder.elapsedMs, level = recorder.sample())
            }
        }
        return true
    }

    fun lock() {
        val current = _state.value as? VoiceComposerState.Recording ?: return
        _state.value = current.copy(locked = true)
    }

    /** Ends recording and keeps the clip for listening — or nothing, if it was too short. */
    fun stopToPreview() {
        if (_state.value !is VoiceComposerState.Recording) return
        val recording = endRecording()
        _state.value = recording?.let(VoiceComposerState::Preview) ?: VoiceComposerState.Idle
    }

    /** Hands over the clip to send, from either recording or preview. Null if it was too short. */
    fun take(): VoiceRecording? {
        val recording = when (val current = _state.value) {
            is VoiceComposerState.Recording -> endRecording()
            is VoiceComposerState.Preview -> current.recording
            VoiceComposerState.Idle -> null
        }
        stopPreviewPlayback()
        _state.value = VoiceComposerState.Idle
        return recording
    }

    fun discard() {
        take()?.file?.delete()
    }

    fun togglePreview(recording: VoiceRecording) =
        player.toggle(previewKey(recording), { recording.file })

    fun seekPreview(recording: VoiceRecording, fraction: Float) =
        player.seek(previewKey(recording), fraction, { recording.file })

    fun previewKey(recording: VoiceRecording): String = recording.file.name

    private fun endRecording(): VoiceRecording? {
        meterJob?.cancel()
        return recorder.stop()
    }

    private fun stopPreviewPlayback() {
        (_state.value as? VoiceComposerState.Preview)?.let { player.stopIf(previewKey(it.recording)) }
    }

    override fun onCleared() {
        ProcessLifecycleOwner.get().lifecycle.removeObserver(backgroundObserver)
        discard()
        super.onCleared()
    }

    private companion object {
        const val SAMPLE_MS = 60L
    }
}
