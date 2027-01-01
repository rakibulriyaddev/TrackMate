package com.trackmate.app.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject

/** A finished recording, ready to preview or send. */
data class VoiceRecording(val file: File, val durationMs: Int, val waveform: List<Int>)

/**
 * Records one voice message at a time: AAC in an MP4 container, mono, 32 kbps (~240 KB a minute).
 * Not Opus, which `MediaRecorder` only encodes from API 29. Main thread only. The caller polls
 * [sample] to drive the level meter; the same samples become the waveform.
 */
class VoiceRecorder @Inject constructor(
    @ApplicationContext private val context: Context,
    private val files: VoiceFileStore,
) {
    private class Session(val recorder: MediaRecorder, val file: File, val startedAt: Long) {
        val samples = mutableListOf<Int>()
    }

    private val audioManager = context.getSystemService(AudioManager::class.java)
    private var session: Session? = null
    private var focusRequest: AudioFocusRequest? = null

    val isRecording: Boolean get() = session != null

    val elapsedMs: Int
        get() = session?.let { (SystemClock.elapsedRealtime() - it.startedAt).toInt().coerceAtMost(MAX_DURATION_MS) } ?: 0

    /**
     * Starts recording; false if the microphone isn't available (e.g. in use by a call).
     * [onInterrupted] fires when recording has to end on its own — the [MAX_DURATION_MS] limit, or
     * a call or another app taking the audio. The caller should then call [stop] and keep the clip.
     */
    fun start(onInterrupted: () -> Unit): Boolean {
        cancel()
        if (!requestFocus(onInterrupted)) return false
        val file = files.newRecording()
        val recorder = newMediaRecorder()
        return try {
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            recorder.setAudioChannels(1)
            recorder.setAudioSamplingRate(24_000)
            recorder.setAudioEncodingBitRate(32_000)
            recorder.setMaxDuration(MAX_DURATION_MS)
            recorder.setOutputFile(file.path)
            recorder.setOnInfoListener { _, what, _ ->
                if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) onInterrupted()
            }
            recorder.setOnErrorListener { _, _, _ -> onInterrupted() }
            recorder.prepare()
            recorder.start()
            session = Session(recorder, file, SystemClock.elapsedRealtime())
            true
        } catch (e: Exception) { // IOException, or IllegalState/RuntimeException from the media server
            Log.w(TAG, "Couldn't start recording", e)
            recorder.release()
            file.delete()
            abandonFocus()
            false
        }
    }

    /** Takes a loudness reading, 0–1 for the level meter. */
    fun sample(): Float {
        val current = session ?: return 0f
        val amplitude = runCatching { current.recorder.maxAmplitude }.getOrDefault(0)
        current.samples += amplitude
        return (amplitude / MAX_AMPLITUDE).coerceIn(0f, 1f)
    }

    /** Ends the recording. Null (and nothing kept) if it's under [MIN_DURATION_MS] or unusable. */
    fun stop(): VoiceRecording? {
        val current = session ?: return null
        val duration = elapsedMs
        session = null
        val usable = runCatching { current.recorder.stop() } // throws if nothing was captured
            .onFailure { Log.w(TAG, "Recording had no usable audio", it) }
            .isSuccess
        current.recorder.release()
        abandonFocus()
        if (!usable || duration < MIN_DURATION_MS) {
            current.file.delete()
            return null
        }
        return VoiceRecording(current.file, duration, reduceWaveform(current.samples))
    }

    fun cancel() {
        stop()?.file?.delete()
    }

    private fun newMediaRecorder(): MediaRecorder =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

    /** Silences other audio while recording. */
    private fun requestFocus(onLost: () -> Unit): Boolean {
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setOnAudioFocusChangeListener { change -> if (change < 0) onLost() }
            .build()
        if (audioManager.requestAudioFocus(request) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return false
        focusRequest = request
        return true
    }

    private fun abandonFocus() {
        focusRequest?.let(audioManager::abandonAudioFocusRequest)
        focusRequest = null
    }

    companion object {
        const val MAX_DURATION_MS = 5 * 60 * 1000
        const val MIN_DURATION_MS = 1_000
        private const val MAX_AMPLITUDE = 32_767f
        private const val TAG = "VoiceRecorder"
    }
}
