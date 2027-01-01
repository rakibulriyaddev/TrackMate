package com.trackmate.app.domain.model

import java.util.Locale
import kotlin.math.roundToInt

/** The audio part of a voice message. The file itself is fetched on first play. */
data class VoiceClip(
    val durationMs: Int,
    /** Loudness bars, each 0–100. */
    val waveform: List<Int>,
    /** UserIds who have played it (never includes the sender). */
    val playedBy: List<String> = emptyList(),
    /** Set only while the message is still in the outbox: the recording on this device. */
    val localPath: String? = null,
) {
    companion object {
        /** Same text the server stores as the message's label (`ChatController.VoiceLabel`), so a
         * pending bubble quotes and previews exactly like the real message that replaces it. */
        fun label(durationMs: Int): String = "🎤 Voice message (${formatClock(durationMs)})"

        /** A clip's length, "0:05" or "4:59": rounded, and never "0:00". */
        fun formatClock(durationMs: Int): String = clock((durationMs / 1000f).roundToInt().coerceAtLeast(1))

        /** A running position: counts whole seconds up from "0:00". */
        fun formatElapsed(elapsedMs: Int): String = clock(elapsedMs / 1000)

        private fun clock(seconds: Int) = "%d:%02d".format(Locale.ROOT, seconds / 60, seconds % 60)
    }
}
