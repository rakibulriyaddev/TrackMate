package com.trackmate.app.core.audio

import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Bars per voice message; the server accepts at most 64. */
const val WAVEFORM_BARS = 40

/**
 * Condenses raw `MediaRecorder.maxAmplitude` samples into [bars] values of 0–100: the peak of each
 * slice, relative to the loudest one so quiet recordings still show a shape, on a square-root
 * curve because speech is mostly far below its peaks. Recordings with fewer samples than bars
 * repeat samples rather than leave gaps.
 */
fun reduceWaveform(samples: List<Int>, bars: Int = WAVEFORM_BARS): List<Int> {
    val loudest = samples.maxOrNull() ?: 0
    if (loudest <= 0) return List(bars) { 0 }
    return List(bars) { bar ->
        val from = (bar.toLong() * samples.size / bars).toInt()
        val to = ((bar + 1).toLong() * samples.size / bars).toInt().coerceAtLeast(from + 1)
        val peak = samples.subList(from, to).max()
        (sqrt(peak.toFloat() / loudest) * 100).roundToInt().coerceIn(0, 100)
    }
}
