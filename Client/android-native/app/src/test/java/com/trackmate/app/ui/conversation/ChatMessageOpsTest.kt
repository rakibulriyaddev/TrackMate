package com.trackmate.app.ui.conversation

import com.trackmate.app.domain.model.ChatMessage
import com.trackmate.app.domain.model.VoiceClip
import com.trackmate.app.domain.model.applyMessageUpdate
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatMessageOpsTest {
    private fun msg(
        id: String,
        order: Int,
        text: String? = "hi",
        replyTo: String? = null,
        replyContent: String? = null,
        pending: Boolean = false,
        clientId: String? = null,
    ) = ChatMessage(
        id = id,
        conversationId = "c",
        senderId = "u1",
        senderName = "U1",
        order = order,
        text = text,
        sentAt = Instant.EPOCH,
        replyToMessageId = replyTo,
        replyToMessageContent = replyContent,
        isPending = pending,
        clientMessageId = clientId,
    )

    private val ann = MentionCandidate("a", "Ann", null)
    private val annLee = MentionCandidate("al", "Ann Lee", null)
    private val bob = MentionCandidate("b", "Bob", null)
    private val me = MentionCandidate("me", "Me Myself", null)

    @Test fun extractsMentionsPresentInText() =
        assertEquals(listOf("b"), extractMentions("hey @Bob look", listOf(ann, bob), "me"))

    @Test fun longestNameWinsOverPrefix() =
        assertEquals(listOf("al"), extractMentions("@Ann Lee hi", listOf(ann, annLee), "me"))

    @Test fun bothPrefixAndLongNameWhenBothTyped() =
        assertEquals(setOf("al", "a"), extractMentions("@Ann Lee and @Ann", listOf(ann, annLee), "me").toSet())

    @Test fun neverMentionsSelf() =
        assertTrue(extractMentions("@Me Myself", listOf(me), "me").isEmpty())

    @Test fun mentionMatchIsCaseInsensitive() =
        assertEquals(listOf("b"), extractMentions("@bob", listOf(bob), "me"))

    @Test fun mergeAppendsNewMessage() {
        val result = listOf(msg("1", 1)).mergeIncoming(msg("2", 2))
        assertTrue(result.appended)
        assertEquals(listOf("1", "2"), result.messages.map { it.id })
    }

    @Test fun mergeIgnoresDuplicate() {
        val result = listOf(msg("1", 1)).mergeIncoming(msg("1", 1))
        assertFalse(result.appended)
        assertEquals(1, result.messages.size)
    }

    @Test fun mergeReplacesPendingPlaceholderBySameClientId() {
        val placeholder = msg("pending-x", ChatMessage.PENDING_SORT_ORDER, pending = true, clientId = "cid")
        val result = listOf(msg("1", 1), placeholder).mergeIncoming(msg("2", 2, clientId = "cid"))
        assertFalse(result.appended)
        assertEquals(listOf("1", "2"), result.messages.map { it.id })
    }

    @Test fun updateReplacesMessageAndRefreshesQuotes() {
        val list = listOf(msg("1", 1, text = "old"), msg("2", 2, replyTo = "1", replyContent = "old"))
        val updated = list.applyMessageUpdate(msg("1", 1, text = "new"))
        assertEquals("new", updated[0].text)
        assertEquals("new", updated[1].replyToMessageContent)
    }

    @Test fun deleteClearsQuoteSnapshot() {
        val list = listOf(msg("1", 1), msg("2", 2, replyTo = "1", replyContent = "hi"))
        val updated = list.applyMessageUpdate(msg("1", 1, text = null).copy(isDeleted = true))
        assertTrue(updated[0].isDeleted)
        assertNull(updated[1].replyToMessageContent)
        assertEquals("1", updated[1].replyToMessageId)
    }

    @Test fun resolvePendingSwapsPlaceholderInOrder() {
        val placeholder = msg("pending-x", ChatMessage.PENDING_SORT_ORDER, pending = true, clientId = "cid")
        val result = listOf(msg("1", 1), placeholder).resolvePending("pending-x", msg("2", 2, clientId = "cid"))
        assertEquals(listOf("1", "2"), result.map { it.id })
    }

    /** Two entries with one id crash the LazyColumn. */
    @Test fun resolvePendingDropsPlaceholderWhenRealAlreadyArrived() {
        val placeholder = msg("pending-x", ChatMessage.PENDING_SORT_ORDER, pending = true, clientId = "cid")
        val real = msg("2", 2, clientId = "cid")
        assertEquals(listOf("2"), listOf(real, placeholder).resolvePending("pending-x", real).map { it.id })
    }

    @Test fun resolvePendingIgnoresOtherScreensPlaceholders() {
        val list = listOf(msg("1", 1))
        assertEquals(list, list.resolvePending("pending-other", msg("9", 9)))
    }

    @Test fun refetchReplacesSentPlaceholderButKeepsUnsentOnes() {
        val sent = msg("pending-a", ChatMessage.PENDING_SORT_ORDER, pending = true, clientId = "a")
        val unsent = msg("pending-b", ChatMessage.PENDING_SORT_ORDER, pending = true, clientId = "b")
        val result = listOf(msg("1", 1, text = "stale"), sent, unsent)
            .mergeRefetched(listOf(msg("1", 1, text = "fresh"), msg("2", 2, clientId = "a")))
        assertEquals(listOf("1", "2", "pending-b"), result.map { it.id })
        assertEquals("fresh", result[0].text)
    }

    private fun voice(id: String, order: Int, sender: String = "u1", playedBy: List<String> = emptyList()) =
        msg(id, order).copy(senderId = sender, voice = VoiceClip(1_000, listOf(50), playedBy))

    @Test fun nextVoiceIsOnlyTheVeryNextMessage() {
        val list = listOf(voice("1", 1), voice("2", 2), msg("3", 3), voice("4", 4))
        assertEquals("2", list.nextVoiceAfter("1")?.id)
        assertNull(list.nextVoiceAfter("2"))
        assertNull(list.nextVoiceAfter("4"))
        assertNull(list.nextVoiceAfter("unknown"))
    }

    @Test fun myVoiceIsListenedOnceTheOthersPlayedIt() {
        val members = setOf("me", "a", "b")
        fun mine(vararg playedBy: String) = voice("1", 1, sender = "me", playedBy = playedBy.toList())
        assertFalse(isListened(mine(), "me", isGroup = false, memberIds = emptySet()))
        assertTrue(isListened(mine("a"), "me", isGroup = false, memberIds = emptySet()))
        assertFalse(isListened(mine("a"), "me", isGroup = true, memberIds = members))
        assertTrue(isListened(mine("a", "b"), "me", isGroup = true, memberIds = members))
        assertFalse(isListened(mine("a"), "me", isGroup = true, memberIds = emptySet())) // not loaded yet
    }

    @Test fun someoneElsesVoiceIsListenedOnceIPlayedIt() {
        assertFalse(isListened(voice("1", 1, "a", listOf("b")), "me", isGroup = true, memberIds = setOf("me", "a", "b")))
        assertTrue(isListened(voice("1", 1, "a", listOf("me")), "me", isGroup = true, memberIds = setOf("me", "a", "b")))
    }

    @Test fun snapshotTruncatesLikeServer() {
        val long = "x".repeat(150)
        assertEquals("x".repeat(100) + "…", ChatMessage.snapshotOf(long))
    }
}
