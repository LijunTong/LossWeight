package com.joont.loseweight.domain.ai

enum class AiInsightTask {
    PERIOD_SUMMARY,
    WEIGHT_TREND,
    STAGE_REVIEW_SUMMARY,
    NEXT_MEAL,
    NEXT_STEP,
    GENERAL_ADVICE,
}

enum class NextStepFocus {
    SAFETY,
    TRACKING,
    PLAN_REVIEW,
    PROTEIN_FIRST,
    ACTIVITY,
    KEEP_RHYTHM,
}

data class AiInsightSuggestion(
    val title: String,
    val bodyMarkdown: String,
    val evidenceIds: List<String>,
    val foodCandidateId: String? = null,
)

data class AiInsight(
    val task: AiInsightTask,
    val primary: AiInsightSuggestion,
    val alternatives: List<AiInsightSuggestion> = emptyList(),
    val nextStepFocus: NextStepFocus? = null,
)

enum class AiInsightSlot {
    PRIMARY,
    ALTERNATIVE_1,
    ALTERNATIVE_2,
}

data class AiFoodCandidateSource(
    val foodId: String,
    val name: String,
    val portionLabel: String,
    val defaultGrams: Double,
    val kcalPer100g: Double,
    val proteinPer100g: Double,
    val fatPer100g: Double,
    val carbsPer100g: Double,
    val favorite: Boolean,
    val mealRank: Int,
    val usageCount: Int,
)

data class AiFoodCandidate(
    val candidateId: String,
    val name: String,
    val portionLabel: String,
    val grams: Double,
    val kcal: Int,
    val proteinG: Double,
    val fatG: Double,
    val carbsG: Double,
)

data class AiFoodCandidateBundle(
    val publicCandidates: List<AiFoodCandidate>,
    val foodIdsByCandidateId: Map<String, String>,
)
