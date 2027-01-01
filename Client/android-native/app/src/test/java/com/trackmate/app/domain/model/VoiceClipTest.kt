package com.trackmate.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceClipTest {
    @Test fun lengthRoundsToTheSecondAndIsNeverZero() {
        assertEquals("0:01", VoiceClip.formatClock(200))
        assertEquals("0:12", VoiceClip.formatClock(12_400))
        assertEquals("0:13", VoiceClip.formatClock(12_500))
        assertEquals("1:05", VoiceClip.formatClock(65_000))
        assertEquals("5:00", VoiceClip.formatClock(300_000))
    }

    @Test fun elapsedCountsWholeSecondsFromZero() {
        assertEquals("0:00", VoiceClip.formatElapsed(999))
        assertEquals("1:01", VoiceClip.formatElapsed(61_999))
    }

    /** Must match ChatController.VoiceLabel, which the server stores for the same clip. */
    @Test fun labelMatchesServer() =
        assertEquals("🎤 Voice message (0:05)", VoiceClip.label(5_000))
}
