package com.trackmate.app.data.repository

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PendingSendTest {
    private val json = Json { ignoreUnknownKeys = true }

    /** chat_outbox.json written by a version without voice messages must still load. */
    @Test fun readsQueueFileFromBeforeVoice() {
        val old = """[{"localId":"pending-1","conversationId":"c","text":"hi","clientMessageId":"cid"}]"""
        val item = json.decodeFromString<List<PendingSend>>(old).single()
        assertEquals("hi", item.text)
        assertNull(item.voice)
    }

    @Test fun voiceSurvivesARoundTrip() {
        val item = PendingSend("l", "c", "label", clientMessageId = "cid", voice = PendingVoice("/f.m4a", 5_000, listOf(1, 100)))
        assertEquals(item, json.decodeFromString<PendingSend>(json.encodeToString(item)))
    }
}
