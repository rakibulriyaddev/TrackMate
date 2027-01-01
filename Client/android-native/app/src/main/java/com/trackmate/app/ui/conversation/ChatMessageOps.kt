package com.trackmate.app.ui.conversation

import com.trackmate.app.core.audio.VoiceRecording
import com.trackmate.app.data.repository.PendingVoice
import com.trackmate.app.data.repository.pendingMessageId
import com.trackmate.app.domain.model.ChatMessage
import com.trackmate.app.domain.model.VoiceClip
import java.time.Instant
import java.util.UUID

/** Someone who can be @mentioned (and whose mentions are highlighted) in a group chat. */
data class MentionCandidate(
    val userId: String,
    val name: String,
    val photoUrl: String?,
)

internal data class MergeResult(val messages: List<ChatMessage>, val appended: Boolean)

/**
 * Merges a live/sent [message] into a chronological list: no-op if its id is already there;
 * replaces a pending outbox placeholder with the same `clientMessageId` in place (so an echo of
 * our own queued send doesn't show twice); otherwise appends. Result is re-sorted by order.
 * Shared by the main chat and the thread screen.
 */
internal fun List<ChatMessage>.mergeIncoming(message: ChatMessage): MergeResult {
    if (any { it.id == message.id }) return MergeResult(this, appended = false)
    val placeholderIndex = message.clientMessageId?.let { cmid ->
        indexOfFirst { it.isPending && it.clientMessageId == cmid }
    } ?: -1
    return if (placeholderIndex >= 0) {
        MergeResult(toMutableList().apply { set(placeholderIndex, message) }.sortedBy { it.order }, appended = false)
    } else {
        MergeResult((this + message).sortedBy { it.order }, appended = true)
    }
}

/**
 * Swaps the outbox placeholder [localId] for the [real] message it became. If [real] is already
 * in the list (a reconnect re-fetch can get there first) the placeholder is simply dropped — two
 * entries with one id would crash the list, which is keyed by it. No-op without a placeholder.
 */
internal fun List<ChatMessage>.resolvePending(localId: String, real: ChatMessage): List<ChatMessage> =
    if (none { it.id == localId }) this
    else (filterNot { it.id == localId || it.id == real.id } + real).sortedBy { it.order }

/**
 * Merges a re-fetched [page] after a reconnect: fetched copies overwrite stale ones, and a
 * placeholder whose send turns out to have reached the server gives way to the real message.
 * Other placeholders stay.
 */
internal fun List<ChatMessage>.mergeRefetched(page: List<ChatMessage>): List<ChatMessage> {
    val fetchedClientIds = page.mapNotNullTo(HashSet()) { it.clientMessageId }
    val byId = filterNot { (it.isPending || it.isFailed) && it.clientMessageId in fetchedClientIds }
        .associateByTo(LinkedHashMap()) { it.id }
    for (message in page) byId[message.id] = message
    return byId.values.sortedBy { it.order }
}

/** The bubble shown for a voice message while the outbox uploads it. */
internal fun pendingVoiceMessage(
    recording: VoiceRecording,
    conversationId: String,
    senderId: String?,
    replyTo: ChatMessage?,
    threadRootId: String? = null,
) = ChatMessage(
    id = pendingMessageId(),
    conversationId = conversationId,
    senderId = senderId.orEmpty(),
    senderName = "You",
    order = ChatMessage.PENDING_SORT_ORDER,
    text = VoiceClip.label(recording.durationMs),
    sentAt = Instant.now(),
    replyToMessageId = replyTo?.id,
    replyToMessageContent = replyTo?.text,
    isPending = true,
    clientMessageId = UUID.randomUUID().toString(),
    threadRootId = threadRootId,
    voice = VoiceClip(recording.durationMs, recording.waveform, localPath = recording.file.path),
)

/** The outbox's half of a pending voice message. Null for a text message. */
internal fun ChatMessage.toPendingVoice(): PendingVoice? = voice?.localPath?.let { path ->
    PendingVoice(path, voice.durationMs, voice.waveform)
}

/**
 * The voice message to play after the one with [finishedKey] ends: the very next message in
 * [this] chronological list, if it's a voice message too. Anything in between ends the run.
 */
internal fun List<ChatMessage>.nextVoiceAfter(finishedKey: String): ChatMessage? {
    val index = indexOfFirst { it.voice != null && it.playbackKey == finishedKey }
    if (index < 0) return null
    return getOrNull(index + 1)?.takeIf { it.voice != null && !it.isDeleted }
}

/**
 * Whether to show a voice message as listened to. Someone else's: I have played it. Mine: the
 * other person has, or in a group every other member in [memberIds] has (false until the members
 * are loaded).
 */
internal fun isListened(message: ChatMessage, currentUserId: String?, isGroup: Boolean, memberIds: Set<String>): Boolean {
    val playedBy = message.voice?.playedBy.orEmpty()
    if (!message.isMine(currentUserId)) return currentUserId in playedBy
    if (!isGroup) return playedBy.isNotEmpty()
    val others = memberIds - currentUserId.orEmpty()
    return others.isNotEmpty() && playedBy.containsAll(others)
}

/**
 * UserIds whose `@Full Name` appears in [text]. Mentions are derived from the text at send time
 * rather than tracked per pick, so deleting or retyping a mention just works, and an edit keeps
 * whatever mentions are still in the text. Longest names match first so "@Ann Lee" isn't taken
 * as "@Ann".
 */
internal fun extractMentions(text: String, candidates: List<MentionCandidate>, selfId: String?): List<String> {
    var remaining = text
    val found = mutableListOf<String>()
    for (candidate in candidates.sortedByDescending { it.name.length }) {
        if (candidate.userId == selfId || candidate.name.isBlank()) continue
        val token = "@${candidate.name}"
        if (remaining.contains(token, ignoreCase = true)) {
            found += candidate.userId
            remaining = remaining.replace(token, "", ignoreCase = true)
        }
    }
    return found
}
