package com.trackmate.app.core.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** What the player is doing. [key] names the loaded clip; null means nothing is loaded. */
data class VoicePlaybackState(
    val key: String? = null,
    val isLoading: Boolean = false,
    val isPlaying: Boolean = false,
    /** Played part, 0–1. */
    val progress: Float = 0f,
    val positionMs: Int = 0,
    val speed: Float = 1f,
)

/**
 * Plays voice clips, one at a time across the whole app — starting one stops the other. Main
 * thread only. Pauses when the app leaves the foreground, when another app takes the audio, and
 * when headphones are unplugged. The chosen speed carries over to the next clip.
 */
@Singleton
class VoicePlayer @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioManager = context.getSystemService(AudioManager::class.java)

    private val _state = MutableStateFlow(VoicePlaybackState())
    val state: StateFlow<VoicePlaybackState> = _state.asStateFlow()

    private val _finished = MutableSharedFlow<String>(extraBufferCapacity = 1)

    /** Key of a clip that just played to its end (not one that was paused or stopped). */
    val finished: SharedFlow<String> = _finished.asSharedFlow()

    private var player: MediaPlayer? = null
    private var loadJob: Job? = null
    private var tickJob: Job? = null

    private val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        .setAudioAttributes(SpeechAttributes)
        .setWillPauseWhenDucked(true) // speech under a navigation prompt is lost, so pause instead
        .setOnAudioFocusChangeListener { change -> if (change < 0) pause() }
        .build()

    private val unpluggedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = pause()
    }

    init {
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) = pause()
        })
        ContextCompat.registerReceiver(
            context,
            unpluggedReceiver,
            IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    /** Play/pause button: pauses or resumes [key] if it's loaded, otherwise starts it. */
    fun toggle(key: String, source: suspend () -> File, onStarted: () -> Unit = {}) {
        val current = _state.value
        when {
            current.key != key -> start(key, 0f, source, onStarted)
            current.isLoading -> stop()
            current.isPlaying -> pause()
            else -> resume()
        }
    }

    /** Jumps to [fraction] of [key], starting it there if it isn't loaded. */
    fun seek(key: String, fraction: Float, source: suspend () -> File, onStarted: () -> Unit = {}) {
        val active = player
        if (_state.value.key != key) {
            start(key, fraction, source, onStarted)
        } else if (active != null) {
            active.seekTo((active.duration * fraction).toInt())
            _state.update { it.copy(progress = fraction, positionMs = (active.duration * fraction).toInt()) }
        }
    }

    /** 1x → 1.5x → 2x → 1x. */
    fun cycleSpeed() {
        val next = Speeds[(Speeds.indexOf(_state.value.speed) + 1) % Speeds.size]
        _state.update { it.copy(speed = next) }
        // Setting a speed on a paused MediaPlayer starts it, so that waits for resume().
        if (_state.value.isPlaying) applySpeed()
    }

    fun pause() {
        if (_state.value.isLoading) return stop() // don't start talking once the app is hidden
        if (!_state.value.isPlaying) return
        player?.pause()
        tickJob?.cancel()
        audioManager.abandonAudioFocusRequest(focusRequest)
        _state.update { it.copy(isPlaying = false) }
    }

    fun stop() {
        loadJob?.cancel()
        tickJob?.cancel()
        player?.release()
        player = null
        audioManager.abandonAudioFocusRequest(focusRequest)
        _state.update { VoicePlaybackState(speed = it.speed) }
    }

    /** [stop], but only if [key] is what's loaded. */
    fun stopIf(key: String?) {
        if (key != null && _state.value.key == key) stop()
    }

    private fun start(key: String, fraction: Float, source: suspend () -> File, onStarted: () -> Unit) {
        stop()
        _state.update { it.copy(key = key, isLoading = true, progress = fraction) }
        loadJob = scope.launch {
            val loaded = try {
                prepare(source())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // A failed download already showed the global error snackbar.
                Log.w(TAG, "Couldn't load voice clip", e)
                null
            }
            if (loaded == null) {
                stop()
                return@launch
            }
            player = loaded
            loaded.setOnCompletionListener { onCompleted(key) }
            loaded.setOnErrorListener { _, _, _ -> stop(); true }
            if (fraction > 0f) loaded.seekTo((loaded.duration * fraction).toInt())
            _state.update { it.copy(isLoading = false) }
            if (resume()) onStarted()
        }
    }

    private suspend fun prepare(file: File): MediaPlayer {
        val created = MediaPlayer() // on the main looper, so callbacks arrive there
        try {
            created.setAudioAttributes(SpeechAttributes)
            withContext(Dispatchers.IO) {
                created.setDataSource(file.path)
                created.prepare()
            }
        } catch (e: Exception) { // including cancellation: nobody else will release it
            created.release()
            throw e
        }
        return created
    }

    private fun resume(): Boolean {
        val active = player ?: return false
        if (audioManager.requestAudioFocus(focusRequest) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return false
        active.start()
        applySpeed()
        _state.update { it.copy(isPlaying = true) }
        tickJob?.cancel()
        tickJob = scope.launch {
            while (isActive) {
                val length = active.duration.coerceAtLeast(1)
                val position = active.currentPosition
                _state.update { it.copy(progress = (position.toFloat() / length).coerceIn(0f, 1f), positionMs = position) }
                delay(TICK_MS)
            }
        }
        return true
    }

    private fun onCompleted(key: String) {
        stop()
        _finished.tryEmit(key)
    }

    private fun applySpeed() {
        val active = player ?: return
        runCatching { active.playbackParams = active.playbackParams.setSpeed(_state.value.speed) }
            .onFailure { Log.w(TAG, "Playback speed not supported", it) }
    }

    private companion object {
        const val TAG = "VoicePlayer"
        const val TICK_MS = 60L
        val Speeds = listOf(1f, 1.5f, 2f)
        val SpeechAttributes: AudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
    }
}
