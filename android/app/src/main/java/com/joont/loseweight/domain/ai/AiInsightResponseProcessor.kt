package com.joont.loseweight.domain.ai

sealed interface AiInsightResponseResult {
    data class Validated(
        val displayText: String,
        val structuredJson: String,
    ) : AiInsightResponseResult

    data class Plain(
        val displayText: String,
        val rawContent: String,
    ) : AiInsightResponseResult

    data class Fallback(val displayText: String) : AiInsightResponseResult
}

object AiInsightResponseProcessor {
    const val FALLBACK_TEXT = "这次回复没有通过本机校验，我没有展示未经核实的内容。你可以重新询问，或继续手动记录。"

    fun process(
        raw: String,
        requestedTask: AiInsightTask?,
        context: AiInsightContext?,
        foodCandidates: AiFoodCandidateBundle? = null,
    ): AiInsightResponseResult {
        val parsed = AiEnvelopeParser.parse(raw) as? AiParseResult.Success
            ?: return AiInsightResponseResult.Fallback(FALLBACK_TEXT)
        val envelope = parsed.envelope
        if (envelope.kind != AiResponseKind.INSIGHT) {
            if (requestedTask != null) return AiInsightResponseResult.Fallback(FALLBACK_TEXT)
            return AiInsightResponseResult.Plain(
                displayText = AiSafeDisplayText.fromRaw(envelope.text),
                rawContent = raw,
            )
        }
        val activeContext = context ?: return AiInsightResponseResult.Fallback(FALLBACK_TEXT)
        return when (
            val result = AiInsightValidator.validate(
                envelope = envelope,
                requestedTask = requestedTask,
                context = activeContext,
                capabilities = AiInsightCapabilities(
                    foodCandidates?.publicCandidates?.map { it.candidateId }?.toSet().orEmpty(),
                ),
            )
        ) {
            is AiInsightValidationResult.Rejected -> AiInsightResponseResult.Fallback(FALLBACK_TEXT)
            is AiInsightValidationResult.Valid -> AiInsightResponseResult.Validated(
                displayText = envelope.text,
                structuredJson = AiStoredEnvelopeCodec.encode(envelope, result.evidence, foodCandidates),
            )
        }
    }
}
