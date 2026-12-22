package com.joont.loseweight.ui.ai

import com.joont.loseweight.domain.ai.AiChatMessage
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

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
        .filter { it.text.isNotBlank() }
        .toList()
        .takeLast(limit)
        .map { AiChatMessage(if (it.role == "assistant") "assistant" else "user", it.text) }

internal fun formatAiMessageTimestamp(
    createdAtMillis: Long,
    nowMillis: Long = System.currentTimeMillis(),
    zoneId: ZoneId = ZoneId.systemDefault(),
): String {
    val created = Instant.ofEpochMilli(createdAtMillis).atZone(zoneId)
    val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
    val time = String.format(Locale.US, "%02d:%02d", created.hour, created.minute)
    return when (created.toLocalDate()) {
        today -> time
        today.minusDays(1) -> "昨天 $time"
        else -> if (created.year == today.year) {
            "${created.monthValue}月${created.dayOfMonth}日 $time"
        } else {
            "${created.year}年${created.monthValue}月${created.dayOfMonth}日 $time"
        }
    }
}

private val conversationOrder = compareBy<AiChatEntry> { it.createdAtMillis }.thenBy { it.id }
