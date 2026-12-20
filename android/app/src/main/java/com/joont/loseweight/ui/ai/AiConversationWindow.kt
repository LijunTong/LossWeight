package com.joont.loseweight.ui.ai

import com.joont.loseweight.domain.ai.AiChatMessage

internal fun mergeRecentConversationPage(
    current: List<AiChatEntry>,
    recent: List<AiChatEntry>,
): List<AiChatEntry> {
    if (recent.isEmpty()) return emptyList()
    val recentIds = recent.mapTo(mutableSetOf()) { it.id }
    val oldestRecent = recent.minWith(conversationOrder)
    val older = current.filter { entry ->
        entry.id !in recentIds && conversationOrder.compare(entry, oldestRecent) < 0
    }
    return (older + recent)
        .associateBy { it.id }
        .values
        .sortedWith(conversationOrder)
}

internal fun mergeEarlierConversationPage(
    current: List<AiChatEntry>,
    older: List<AiChatEntry>,
): List<AiChatEntry> =
    (current + older)
        .associateBy { it.id }
        .values
        .sortedWith(conversationOrder)

internal fun aiRequestHistory(
    entries: List<AiChatEntry>,
    excludedIds: Set<String> = emptySet(),
    limit: Int = 6,
): List<AiChatMessage> =
    entries.asSequence()
        .filterNot { it.id in excludedIds }
        .toList()
        .takeLast(limit)
        .map { AiChatMessage(if (it.role == "assistant") "assistant" else "user", it.rawContent ?: it.text) }

private val conversationOrder = compareBy<AiChatEntry> { it.createdAtMillis }.thenBy { it.id }
