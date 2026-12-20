package com.joont.loseweight.domain.ai

enum class AiResponseKind {
    ANSWER,
    CLARIFICATION,
    RECORD_DRAFTS,
    DISH_ESTIMATE,
    SAFETY_BOUNDARY,
    OUT_OF_SCOPE,
}

data class AiEnvelope(
    val kind: AiResponseKind,
    val text: String,
    val clarification: String? = null,
    val drafts: List<AiRecordDraft> = emptyList(),
    val dish: DishEstimateDraft? = null,
    val safety: String? = null,
)

sealed interface AiRecordDraft

data class FoodDraft(
    val date: String?,
    val meal: String?,
    val name: String,
    val grams: Double?,
    val kcal: Double?,
    val proteinG: Double?,
    val fatG: Double?,
    val carbsG: Double?,
    val matchedFoodId: String? = null,
    val assumptions: List<String> = emptyList(),
) : AiRecordDraft

data class WeightDraft(
    val date: String?,
    val kg: Double,
    val note: String? = null,
) : AiRecordDraft

data class WaterDraft(
    val date: String?,
    val ml: Int,
) : AiRecordDraft

data class ExerciseDraft(
    val date: String?,
    val typeId: String?,
    val name: String,
    val durationMin: Int,
    val intensity: String? = null,
    val manualKcal: Int? = null,
    val note: String? = null,
) : AiRecordDraft

data class RecipeComponentDraft(
    val name: String,
    val grams: Double?,
    val matchedFoodId: String? = null,
    val estimatedKcalPer100g: Double? = null,
    val estimatedProteinPer100g: Double? = null,
    val estimatedFatPer100g: Double? = null,
    val estimatedCarbsPer100g: Double? = null,
)

data class DishEstimateDraft(
    val name: String,
    val meal: String? = null,
    val servingLabel: String? = null,
    val servingGrams: Double? = null,
    val totalGrams: Double? = null,
    val components: List<RecipeComponentDraft>,
    val kcalMin: Double? = null,
    val kcalMax: Double? = null,
    val proteinG: Double? = null,
    val fatG: Double? = null,
    val carbsG: Double? = null,
    val assumptions: List<String> = emptyList(),
    val confidence: String = "LOW",
    val followUpQuestion: String? = null,
)

sealed interface AiParseResult {
    data class Success(val envelope: AiEnvelope) : AiParseResult
    data class Failure(val reason: String) : AiParseResult
}

enum class AiContextScope {
    STANDARD,
    DETAILED,
}

data class AiHealthContextInput(
    val targetKcal: Int?,
    val proteinG: Int?,
    val fatG: Int?,
    val carbsG: Int?,
    val currentWeightKg: Double?,
    val goalWeightKg: Double?,
    val sevenDayChangeKg: Double?,
    val todayConsumedKcal: Int?,
    val todayProteinG: Double?,
    val effectiveDietDays14: Int?,
    val averageIntake14: Int?,
    val averageProtein14: Double?,
    val exerciseMinutes14: Int?,
    val screeningReasons: List<String> = emptyList(),
    val privateNotes: List<String> = emptyList(),
)

data class AiContextSnapshot(
    val text: String,
    val included: List<String>,
)
