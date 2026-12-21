package com.joont.loseweight.data.ai

object AiInsightFeedbackRules {
    fun sanitizeRating(value: String?): String? = when (value?.trim()?.uppercase()) {
        "HELPFUL" -> "HELPFUL"
        "NOT_SUITABLE" -> "NOT_SUITABLE"
        else -> null
    }

    fun shouldPersistAvoidance(explicitAvoid: Boolean): Boolean = explicitAvoid

    fun remainingCandidates(
        rankedFoodIds: List<String>,
        avoidedFoodIds: Set<String>,
        limit: Int,
    ): List<String> = rankedFoodIds.filterNot { it in avoidedFoodIds }.distinct().take(limit.coerceAtLeast(0))
}
