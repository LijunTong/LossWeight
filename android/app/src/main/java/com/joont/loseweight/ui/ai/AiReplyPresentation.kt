package com.joont.loseweight.ui.ai

import com.joont.loseweight.domain.ai.AiEnvelope
import com.joont.loseweight.domain.ai.AiMarkdownFormatter
import com.joont.loseweight.domain.ai.AiParsedReply
import com.joont.loseweight.domain.ai.AiRecordDraft
import com.joont.loseweight.domain.ai.AiReplyAction
import com.joont.loseweight.domain.ai.AiResponseKind

internal data class AiReplyPart(
    val text: String,
    val envelope: AiEnvelope? = null,
)

internal fun assistantDisplayText(storedText: String, envelopeText: String): String =
    storedText.ifBlank { envelopeText }

internal fun aiReplyParts(reply: AiParsedReply): List<AiReplyPart> {
    val envelopes = mutableListOf<AiEnvelope>()
    val pendingRecords = mutableListOf<AiRecordDraft>()
    fun flushRecords() {
        if (pendingRecords.isEmpty()) return
        envelopes += AiEnvelope(
            kind = AiResponseKind.RECORD_DRAFTS,
            text = "",
            drafts = pendingRecords.toList(),
        )
        pendingRecords.clear()
    }
    reply.actions.forEach { action ->
        when (action) {
            is AiReplyAction.Record -> pendingRecords += action.draft
            is AiReplyAction.Dish -> {
                flushRecords()
                envelopes += AiEnvelope(
                    kind = AiResponseKind.DISH_ESTIMATE,
                    text = "",
                    dish = action.draft,
                )
            }
        }
    }
    flushRecords()
    val body = replyDisplayText(reply).ifBlank {
        if (reply.localDataTask != null) "我需要先结合你的本机记录，才能把这件事说清楚。" else ""
    }
    if (envelopes.isEmpty()) {
        return if (body.isBlank()) emptyList() else listOf(AiReplyPart(body))
    }
    return envelopes.mapIndexed { index, envelope ->
        val partText = if (index == 0) body else ""
        AiReplyPart(text = partText, envelope = if (index == 0) envelope.copy(text = body) else envelope)
    }
}

private fun replyDisplayText(reply: AiParsedReply): String {
    val body = reply.text.trim()
    val insight = reply.legacyInsight?.insight ?: return body
    val sections = buildList {
        if (body.isNotBlank()) add(body)
        (listOf(insight.primary) + insight.alternatives).forEach { suggestion ->
            val formatted = AiMarkdownFormatter.format(suggestion.bodyMarkdown).text.trim()
            val section = listOf(suggestion.title.trim(), formatted)
                .filter(String::isNotBlank)
                .joinToString("\n")
            if (section.isNotBlank()) add(section)
        }
    }
    return sections.joinToString("\n\n")
}
