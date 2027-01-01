package com.trackmate.app.core.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WaveformTest {
    @Test fun alwaysReturnsRequestedBarCount() {
        for (count in listOf(1, 7, 40, 41, 5000)) assertEquals(40, reduceWaveform(List(count) { it + 1 }).size)
    }

    @Test fun silenceAndNoSamplesAreFlat() {
        assertEquals(List(40) { 0 }, reduceWaveform(emptyList()))
        assertEquals(List(40) { 0 }, reduceWaveform(List(100) { 0 }))
    }

    @Test fun loudestSliceIsFullHeightAndAllStayInRange() {
        val bars = reduceWaveform(List(1000) { if (it == 500) 32_767 else 300 })
        assertEquals(100, bars.max())
        assertEquals(1, bars.count { it == 100 })
        assertTrue(bars.all { it in 0..100 })
    }

    @Test fun keepsShapeOfQuietRecordings() =
        assertEquals(listOf(50, 100), reduceWaveform(listOf(1, 1, 4, 4), bars = 2))

    /** The server rejects more than 64 bars. */
    @Test fun barCountFitsServerLimit() = assertTrue(WAVEFORM_BARS <= 64)
}
