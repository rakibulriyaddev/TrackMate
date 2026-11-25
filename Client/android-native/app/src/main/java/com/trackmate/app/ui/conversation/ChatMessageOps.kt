package com.trackmate.app.ui.conversation

import com.trackmate.app.domain.model.ChatMessage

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
