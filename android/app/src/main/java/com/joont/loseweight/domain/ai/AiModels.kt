package com.joont.loseweight.domain.ai

import com.joont.loseweight.domain.photo.PhotoNutritionPayload
import com.joont.loseweight.domain.photo.MeasureOrigin

enum class AiResponseKind {
    ANSWER,
    CLARIFICATION,
    RECORD_DRAFTS,
    DISH_ESTIMATE,
    PHOTO_NUTRITION,
    INSIGHT,
    SAFETY_BOUNDARY,
    OUT_OF_SCOPE,
}

data class AiEnvelope(
    val kind: AiResponseKind,
    val text: String,
    val clarification: String? = null,
    val clarificationKey: String? = null,
    val clarificationTask: AiInsightTask? = null,
    val drafts: List<AiRecordDraft> = emptyList(),
    val dish: DishEstimateDraft? = null,
    val safety: String? = null,
    val insight: AiInsight? = null,
    val photo: PhotoNutritionPayload? = null,
)

sealed interface AiRecordDraft {
    val date: String?
}

data class FoodDraft(
    override val date: String?,
    val meal: String?,
    val name: String,
    val grams: Double?,
    val kcal: Double?,
    val proteinG: Double?,
    val fatG: Double?,
    val carbsG: Double?,
    val matchedFoodId: String? = null,
    val assumptions: List<String> = emptyList(),
    val photoOrigin: MeasureOrigin? = null,
) : AiRecordDraft

data class WeightDraft(
    override val date: String?,
    val kg: Double,
    val note: String? = null,
) : AiRecordDraft

data class WaterDraft(
    override val date: String?,
    val ml: Int,
) : AiRecordDraft

data class ExerciseDraft(
    override val date: String?,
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
    GUIDED,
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

data class AiModelOption(
    val id: String,
    val displayName: String = id,
    val hidden: Boolean = false,
) {
    val label: String get() = displayName.trim().ifBlank { id }
}

data class AiModelCatalog(
    val options: List<AiModelOption> = emptyList(),
) {
    val visible: List<AiModelOption> get() = options.filterNot { it.hidden }
    val hiddenCount: Int get() = options.count { it.hidden }
}

object AiModelCatalogRules {
    fun merge(fetchedIds: List<String>, current: AiModelCatalog): AiModelCatalog {
        val existing = current.options.associateBy { it.id }
        val ids = fetchedIds.map { it.trim().take(200) }
            .filter(String::isNotBlank)
            .distinct()
            .take(500)
        val firstLoad = current.options.isEmpty()
        val fetchedSet = ids.toSet()
        val fetched = ids.mapIndexed { index, id ->
            val old = existing[id]
            AiModelOption(
                id = id,
                displayName = old?.displayName?.takeIf(String::isNotBlank) ?: id,
                hidden = old?.hidden ?: (firstLoad && index != 0),
            )
        }
        val retainedHidden = current.options.filter { it.hidden && it.id !in fetchedSet }
        return AiModelCatalog(fetched + retainedHidden)
    }

    fun rename(catalog: AiModelCatalog, id: String, newName: String): AiModelCatalog {
        val name = newName.trim().take(80).ifBlank { id }
        return catalog.copy(options = catalog.options.map { option ->
            if (option.id == id) option.copy(displayName = name) else option
        })
    }

    fun setVisible(catalog: AiModelCatalog, id: String, visible: Boolean): AiModelCatalog {
        if (!visible && catalog.visible.none { it.id != id }) return catalog
        return catalog.copy(options = catalog.options.map { option ->
            if (option.id == id) option.copy(hidden = !visible) else option
        })
    }
}
