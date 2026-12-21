package com.joont.loseweight.domain.ai

sealed interface AiInsightResponseResult {
    data class Validated(
        val displayText: String,
        val structuredJson: String,
        val diagnosticCode: String? = null,
        val diagnosticDetail: String? = null,
    ) : AiInsightResponseResult

    data class Plain(
        val displayText: String,
        val rawContent: String,
        val diagnosticCode: String? = null,
        val diagnosticDetail: String? = null,
        val clarificationKey: String? = null,
        val clarificationTask: AiInsightTask? = null,
    ) : AiInsightResponseResult {
        val requiresLocalData: Boolean
            get() = clarificationKey == AiEnvelopeParser.LOCAL_DATA_REQUIRED_KEY
    }

    data class Fallback(
        val displayText: String,
        val diagnosticCode: String = "AI_RESPONSE_VALIDATION_FALLBACK",
        val diagnosticDetail: String? = null,
    ) : AiInsightResponseResult
}

object AiInsightResponseProcessor {
    const val FALLBACK_TEXT = "这次回答格式不太完整，我没有展示未经确认的内容。你可以再问一次，或继续手动记录。"

    fun process(
        raw: String,
        requestedTask: AiInsightTask?,
        context: AiInsightContext?,
        foodCandidates: AiFoodCandidateBundle? = null,
        allowPlainText: Boolean = false,
    ): AiInsightResponseResult {
        val parsed = when (val result = AiEnvelopeParser.parse(raw, requestedTask)) {
            is AiParseResult.Success -> result
            is AiParseResult.Failure -> {
                if (requestedTask != null && context?.allowsGeneralAdvice() == true) {
                    return AiGeneralAdviceFallback.forTask(
                        requestedTask,
                        diagnosticDetail = "PARSE_FAILED:${result.reason}",
                    )
                }
                if (allowPlainText) {
                    val displayText = AiSafeDisplayText.fromRaw(raw)
                    if (displayText != AiSafeDisplayText.INVALID_FORMAT_MESSAGE) {
                        return AiInsightResponseResult.Plain(
                            displayText = displayText,
                            rawContent = "",
                        )
                    }
                }
                val readable = result.reason in READABLE_PARSE_FAILURE_REASONS
                val displayText = if (readable) AiSafeDisplayText.fromRaw(raw) else AiSafeDisplayText.INVALID_FORMAT_MESSAGE
                if (displayText != AiSafeDisplayText.INVALID_FORMAT_MESSAGE) {
                    return AiInsightResponseResult.Plain(
                        displayText = displayText,
                        rawContent = "",
                        diagnosticCode = "AI_RESPONSE_PARSE_FAILED",
                        diagnosticDetail = result.reason,
                    )
                }
                return AiInsightResponseResult.Fallback(
                    displayText = FALLBACK_TEXT,
                    diagnosticCode = "AI_RESPONSE_PARSE_FAILED",
                    diagnosticDetail = result.reason,
                )
            }
        }
        val envelope = parsed.envelope
        if (
            requestedTask != null &&
            context?.allowsGeneralAdvice() == true &&
            envelope.kind != AiResponseKind.INSIGHT
        ) {
            return AiGeneralAdviceFallback.forTask(
                requestedTask,
                diagnosticDetail = "NON_INSIGHT_WITHOUT_LOCAL_DATA:${envelope.kind.name}",
            )
        }
        if (
            requestedTask != null &&
            envelope.clarificationKey == AiEnvelopeParser.LOCAL_DATA_REQUIRED_KEY
        ) {
            return AiInsightResponseResult.Fallback(
                displayText = "这次分析没有生成可展示的结果，不需要再次发送本机记录。你可以再试一次，或继续手动记录。",
                diagnosticCode = "AI_RESPONSE_VALIDATION_FALLBACK",
                diagnosticDetail = "LOCAL_DATA_REQUEST_AFTER_CONTEXT",
            )
        }
        if (envelope.kind != AiResponseKind.INSIGHT) {
            val displayText = AiSafeDisplayText.fromRaw(envelope.text)
            if (displayText == AiSafeDisplayText.INVALID_FORMAT_MESSAGE) {
                return AiInsightResponseResult.Fallback(
                    displayText = FALLBACK_TEXT,
                    diagnosticCode = "AI_RESPONSE_PARSE_FAILED",
                    diagnosticDetail = "普通回答无法提取可读文本",
                )
            }
            return AiInsightResponseResult.Plain(
                displayText = displayText,
                rawContent = if (requestedTask == null) raw else "",
                clarificationKey = envelope.clarificationKey,
                clarificationTask = envelope.clarificationTask,
            )
        }
        val activeContext = context ?: return AiInsightResponseResult.Fallback(
            displayText = FALLBACK_TEXT,
            diagnosticCode = "AI_RESPONSE_VALIDATION_FALLBACK",
            diagnosticDetail = "MISSING_CONTEXT",
        )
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
            is AiInsightValidationResult.Rejected -> generalAdviceOrFallback(
                envelope = envelope,
                requestedTask = requestedTask,
                context = activeContext,
                rejectedCode = result.code,
            ).let { recovered ->
                if (
                    recovered is AiInsightResponseResult.Fallback &&
                    requestedTask != null &&
                    activeContext.allowsGeneralAdvice() &&
                    result.code in RECOVERABLE_AS_GENERAL_ADVICE
                ) {
                    AiGeneralAdviceFallback.forTask(
                        requestedTask,
                        diagnosticDetail = "VALIDATION_FAILED:${result.code.name}",
                    )
                } else {
                    recovered
                }
            }
            is AiInsightValidationResult.Valid -> AiInsightResponseResult.Validated(
                displayText = envelope.text,
                structuredJson = AiStoredEnvelopeCodec.encode(envelope, result.evidence, foodCandidates),
            )
        }
    }

    private fun generalAdviceOrFallback(
        envelope: AiEnvelope,
        requestedTask: AiInsightTask?,
        context: AiInsightContext,
        rejectedCode: AiInsightRejectCode,
    ): AiInsightResponseResult {
        if (rejectedCode !in RECOVERABLE_AS_GENERAL_ADVICE) {
            return AiInsightResponseResult.Fallback(
                displayText = FALLBACK_TEXT,
                diagnosticCode = "AI_RESPONSE_VALIDATION_FALLBACK",
                diagnosticDetail = rejectedCode.name,
            )
        }
        val source = envelope.insight ?: return AiInsightResponseResult.Fallback(
            displayText = FALLBACK_TEXT,
            diagnosticCode = "AI_RESPONSE_VALIDATION_FALLBACK",
            diagnosticDetail = "MISSING_INSIGHT",
        )
        val primary = source.primary.asGeneralAdvice()
            ?: return AiInsightResponseResult.Fallback(
                displayText = FALLBACK_TEXT,
                diagnosticCode = "AI_RESPONSE_VALIDATION_FALLBACK",
                diagnosticDetail = "PRIMARY_UNAVAILABLE",
            )
        val alternatives = source.alternatives
            .asSequence()
            .take(2)
            .mapNotNull { it.asGeneralAdvice() }
            .toList()
        val lead = clip(envelope.text.trim().ifBlank { primary.title }, MAX_LEAD_LENGTH)
        val sanitized = envelope.copy(
            text = lead,
            insight = AiInsight(
                task = requestedTask ?: context.task,
                primary = primary,
                alternatives = alternatives,
                nextStepFocus = null,
            ),
        )
        return AiInsightResponseResult.Validated(
            displayText = lead,
            structuredJson = AiStoredEnvelopeCodec.encode(sanitized, emptyList(), null),
            diagnosticCode = "AI_VALIDATION_DEGRADED",
            diagnosticDetail = rejectedCode.name,
        )
    }

    private fun AiInsightSuggestion.asGeneralAdvice(): AiInsightSuggestion? {
        val safeTitle = clip(title.trim(), MAX_TITLE_LENGTH)
        val safeBody = clip(bodyMarkdown.trim(), MAX_BODY_LENGTH)
        if (safeTitle.isBlank() || safeBody.isBlank()) return null
        if (AiMarkdownSubset.parse(safeBody) is AiMarkdownParseResult.Failure) return null
        return AiInsightSuggestion(
            title = safeTitle,
            bodyMarkdown = safeBody,
            evidenceIds = emptyList(),
            foodCandidateId = null,
        )
    }

    private fun clip(
        text: String,
        maxLength: Int,
    ): String = if (text.length <= maxLength) {
        text
    } else {
        text.take(maxLength - 1).trimEnd() + "…"
    }

    private val RECOVERABLE_AS_GENERAL_ADVICE = setOf(
        AiInsightRejectCode.TASK_MISMATCH,
        AiInsightRejectCode.LEAD_TOO_LONG,
        AiInsightRejectCode.TITLE_TOO_LONG,
        AiInsightRejectCode.BODY_TOO_LONG,
        AiInsightRejectCode.NUMERIC_CLAIM,
        AiInsightRejectCode.INVALID_EVIDENCE_COUNT,
        AiInsightRejectCode.DUPLICATE_EVIDENCE,
        AiInsightRejectCode.UNKNOWN_EVIDENCE,
        AiInsightRejectCode.TOO_MANY_SUGGESTIONS,
        AiInsightRejectCode.FOCUS_MISMATCH,
        AiInsightRejectCode.MISSING_ASSESSMENT,
    )
    private const val MAX_LEAD_LENGTH = 60
    private const val MAX_TITLE_LENGTH = 32
    private const val MAX_BODY_LENGTH = 320
    private val READABLE_PARSE_FAILURE_REASONS = setOf(
        "未知的 AI 返回类型",
        "缺少 AI 总结",
        "主建议无效",
    )
}
