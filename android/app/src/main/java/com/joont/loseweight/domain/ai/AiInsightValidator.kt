package com.joont.loseweight.domain.ai

import kotlin.math.abs

data class AiInsightCapabilities(
    val candidateIds: Set<String>,
)

enum class AiInsightRejectCode {
    WRONG_KIND,
    MISSING_INSIGHT,
    TASK_MISMATCH,
    LEAD_TOO_LONG,
    TITLE_TOO_LONG,
    BODY_TOO_LONG,
    NUMERIC_CLAIM,
    EMPTY_SUGGESTION,
    INVALID_EVIDENCE_COUNT,
    DUPLICATE_EVIDENCE,
    UNKNOWN_EVIDENCE,
    INVALID_MARKDOWN,
    TOO_MANY_SUGGESTIONS,
    CANDIDATE_NOT_ALLOWED,
    UNKNOWN_CANDIDATE,
    FOCUS_MISMATCH,
    MISSING_ASSESSMENT,
}

sealed interface AiInsightValidationResult {
    data class Valid(
        val insight: AiInsight,
        val evidence: List<AiEvidenceFact>,
    ) : AiInsightValidationResult

    data class Rejected(val code: AiInsightRejectCode) : AiInsightValidationResult
}

object AiInsightValidator {
    private val numberPattern = Regex("""-?\d+(?:\.\d+)?""")

    fun validate(
        envelope: AiEnvelope,
        requestedTask: AiInsightTask?,
        context: AiInsightContext,
        capabilities: AiInsightCapabilities,
    ): AiInsightValidationResult {
        if (envelope.kind != AiResponseKind.INSIGHT) {
            return AiInsightValidationResult.Rejected(AiInsightRejectCode.WRONG_KIND)
        }
        val insight = envelope.insight
            ?: return AiInsightValidationResult.Rejected(AiInsightRejectCode.MISSING_INSIGHT)
        if ((requestedTask != null && requestedTask != insight.task) ||
            (requestedTask == null && context.task != insight.task)
        ) {
            return AiInsightValidationResult.Rejected(AiInsightRejectCode.TASK_MISMATCH)
        }
        if (envelope.text.length > 60) {
            return AiInsightValidationResult.Rejected(AiInsightRejectCode.LEAD_TOO_LONG)
        }
        if (insight.alternatives.size > 2) {
            return AiInsightValidationResult.Rejected(AiInsightRejectCode.TOO_MANY_SUGGESTIONS)
        }
        val suggestions = listOf(insight.primary) + insight.alternatives
        val generalMode = context.allowsGeneralAdvice() && suggestions.all { it.evidenceIds.isEmpty() }
        if (insight.task == AiInsightTask.NEXT_STEP && !generalMode) {
            if (!hasAssessment(context)) {
                return AiInsightValidationResult.Rejected(AiInsightRejectCode.MISSING_ASSESSMENT)
            }
            if (insight.nextStepFocus != context.nextStep?.focus) {
                return AiInsightValidationResult.Rejected(AiInsightRejectCode.FOCUS_MISMATCH)
            }
        }
        if (insight.task != AiInsightTask.NEXT_STEP && insight.nextStepFocus != null) {
            return AiInsightValidationResult.Rejected(AiInsightRejectCode.FOCUS_MISMATCH)
        }

        val factsById = context.facts.associateBy { it.id }
        val cited = mutableListOf<AiEvidenceFact>()
        for (suggestion in suggestions) {
            validationError(insight.task, suggestion, factsById, capabilities, generalMode)?.let {
                return AiInsightValidationResult.Rejected(it)
            }
            val suggestionFacts = suggestion.evidenceIds.mapNotNull(factsById::get)
            if (!numbersSupported(suggestion.title, suggestionFacts) ||
                !numbersSupported(suggestion.bodyMarkdown, suggestionFacts)
            ) {
                return AiInsightValidationResult.Rejected(AiInsightRejectCode.NUMERIC_CLAIM)
            }
            suggestion.evidenceIds.forEach { id -> factsById[id]?.let(cited::add) }
        }
        if (!numbersSupported(envelope.text, cited)) {
            return AiInsightValidationResult.Rejected(AiInsightRejectCode.NUMERIC_CLAIM)
        }
        return AiInsightValidationResult.Valid(
            insight = insight,
            evidence = cited.distinctBy { it.id },
        )
    }

    private fun validationError(
        task: AiInsightTask,
        suggestion: AiInsightSuggestion,
        factsById: Map<String, AiEvidenceFact>,
        capabilities: AiInsightCapabilities,
        allowEmptyEvidence: Boolean,
    ): AiInsightRejectCode? {
        if (suggestion.title.isBlank() || suggestion.bodyMarkdown.isBlank()) {
            return AiInsightRejectCode.EMPTY_SUGGESTION
        }
        if (suggestion.title.length > 32) return AiInsightRejectCode.TITLE_TOO_LONG
        if (suggestion.bodyMarkdown.length > 320) return AiInsightRejectCode.BODY_TOO_LONG
        val evidenceIds = suggestion.evidenceIds
        if ((evidenceIds.isEmpty() && !allowEmptyEvidence) || evidenceIds.size > 3) {
            return AiInsightRejectCode.INVALID_EVIDENCE_COUNT
        }
        if (evidenceIds.distinct().size != evidenceIds.size) {
            return AiInsightRejectCode.DUPLICATE_EVIDENCE
        }
        if (evidenceIds.any { it !in factsById }) {
            return AiInsightRejectCode.UNKNOWN_EVIDENCE
        }
        if (AiMarkdownSubset.parse(suggestion.bodyMarkdown) is AiMarkdownParseResult.Failure) {
            return AiInsightRejectCode.INVALID_MARKDOWN
        }
        val candidateId = suggestion.foodCandidateId
        if (candidateId != null) {
            if (task != AiInsightTask.NEXT_MEAL) return AiInsightRejectCode.CANDIDATE_NOT_ALLOWED
            if (candidateId !in capabilities.candidateIds) return AiInsightRejectCode.UNKNOWN_CANDIDATE
        }
        return null
    }

    private fun hasAssessment(context: AiInsightContext): Boolean {
        val facts = context.facts.associateBy { it.id }
        val effective = facts["nutrition.effective_diet_days_14"] ?: return false
        val sufficient = facts["nutrition.data_sufficient"]?.flagValue ?: return false
        if (effective.numberValue == null) return false
        return if (sufficient) {
            facts["nutrition.avg_kcal_effective"]?.numberValue != null
        } else {
            true
        }
    }

    private fun numbersSupported(
        text: String,
        facts: List<AiEvidenceFact>,
    ): Boolean = numberPattern.findAll(text).all { match ->
        val token = match.value
        val expected = token.toDoubleOrNull() ?: return@all false
        val expectsNegative = token.startsWith("-")
        facts.any { fact ->
            val actual = fact.numberValue ?: return@any false
            if (expectsNegative && actual >= 0.0) return@any false
            val tolerance = if ('.' in token) 0.05 else 0.5
            abs(abs(actual) - abs(expected)) <= tolerance
        }
    }
}
