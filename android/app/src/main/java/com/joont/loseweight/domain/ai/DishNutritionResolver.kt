package com.joont.loseweight.domain.ai

import com.joont.loseweight.domain.model.NutritionSnapshot
import com.joont.loseweight.domain.rules.NutritionCalculator
import com.joont.loseweight.domain.rules.StoredRecordLimits
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.abs

enum class NutritionSource {
    LOCAL_DATABASE,
    LOCAL_COMPOSITION,
    AI_ESTIMATE,
}

data class LocalFoodSnapshot(
    val id: String,
    val name: String,
    val kcalPer100g: Double,
    val proteinPer100g: Double,
    val fatPer100g: Double,
    val carbsPer100g: Double,
    val aliases: List<String> = emptyList(),
    val defaultPortionLabel: String? = null,
    val defaultPortionGrams: Double? = null,
)

data class ResolvedRecipeComponent(
    val name: String,
    val grams: Double,
    val source: NutritionSource,
    val foodId: String?,
    val nutrition: NutritionSnapshot,
)

data class DishResolution(
    val dishName: String,
    val servingLabel: String?,
    val servingGrams: Double,
    val totalGrams: Double,
    val components: List<ResolvedRecipeComponent>,
    val total: NutritionSnapshot,
    val per100g: NutritionSnapshot,
    val kcalMin: Double,
    val kcalMax: Double,
    val sourceSummary: Set<NutritionSource>,
    val requiresEstimateConfirmation: Boolean,
    val assumptions: List<String>,
)

sealed interface DishResolutionResult {
    data class Success(val resolution: DishResolution) : DishResolutionResult
    data class Rejected(val reason: String) : DishResolutionResult
}

object DishNutritionResolver {
    fun resolve(
        draft: DishEstimateDraft,
        foods: List<LocalFoodSnapshot>,
        existingCustomDish: LocalFoodSnapshot? = null,
    ): DishResolutionResult {
        val servingGrams = draft.servingGrams ?: draft.totalGrams
        if (servingGrams == null || !servingGrams.isFinite() || servingGrams !in StoredRecordLimits.DISH_SERVING_GRAMS) {
            return DishResolutionResult.Rejected("菜品份量无效（每份需在 1–2000 g 之间）")
        }
        if (existingCustomDish != null) {
            return exactResolution(draft, existingCustomDish, servingGrams)
        }
        val resolved = mutableListOf<ResolvedRecipeComponent>()
        for (component in draft.components) {
            val grams = component.grams
            if (grams == null || !grams.isFinite() || grams !in StoredRecordLimits.DISH_COMPONENT_GRAMS) {
                return DishResolutionResult.Rejected("配料克数无效")
            }
            val local = component.matchedFoodId?.let { id -> foods.firstOrNull { it.id == id } }
                ?: foods.firstOrNull { it.name == component.name }
            if (local != null) {
                if (!validNutrition(local)) return DishResolutionResult.Rejected("本机食物营养值无效")
                val nutrition = NutritionCalculator.forEntry(
                    local.kcalPer100g,
                    local.proteinPer100g,
                    local.fatPer100g,
                    local.carbsPer100g,
                    grams,
                )
                resolved += ResolvedRecipeComponent(component.name, grams, NutritionSource.LOCAL_COMPOSITION, local.id, nutrition)
            } else {
                val kcal = component.estimatedKcalPer100g
                val protein = component.estimatedProteinPer100g
                val fat = component.estimatedFatPer100g
                val carbs = component.estimatedCarbsPer100g
                if (kcal == null || protein == null || fat == null || carbs == null ||
                    listOf(kcal, protein, fat, carbs).any { !it.isFinite() || it !in 0.0..1000.0 }
                ) {
                    return DishResolutionResult.Rejected("未匹配配料缺少有效估算")
                }
                val nutrition = NutritionCalculator.forEntry(kcal, protein, fat, carbs, grams)
                resolved += ResolvedRecipeComponent(component.name, grams, NutritionSource.AI_ESTIMATE, null, nutrition)
            }
        }
        val total = NutritionSnapshot(
            kcal = resolved.sumOf { it.nutrition.kcal },
            proteinG = NutritionCalculator.sumMacroG(resolved.map { it.nutrition.proteinG }),
            fatG = NutritionCalculator.sumMacroG(resolved.map { it.nutrition.fatG }),
            carbsG = NutritionCalculator.sumMacroG(resolved.map { it.nutrition.carbsG }),
        )
        val totalGrams = draft.totalGrams ?: resolved.sumOf { it.grams }
        if (!totalGrams.isFinite() || totalGrams !in StoredRecordLimits.DISH_TOTAL_GRAMS) return DishResolutionResult.Rejected("菜品总克数无效")
        val sources = resolved.map { it.source }.toSet()
        val hasAi = NutritionSource.AI_ESTIMATE in sources
        val fallbackMin = if (hasAi) floor(total.kcal * 0.8).toDouble() else total.kcal.toDouble()
        val fallbackMax = if (hasAi) (total.kcal * 1.2).roundToInt().toDouble() else total.kcal.toDouble()
        val min = draft.kcalMin ?: fallbackMin
        val max = draft.kcalMax ?: fallbackMax
        if (!min.isFinite() || !max.isFinite() || min < 0.0 || max < min) {
            return DishResolutionResult.Rejected("热量估算范围无效")
        }
        val per100g = per100g(total, totalGrams)
        if (!StoredRecordLimits.isValidStoredFoodNutrition(per100g.kcal.toDouble(), per100g.proteinG, per100g.fatG, per100g.carbsG)) {
            return DishResolutionResult.Rejected("菜品营养估算超出可保存范围")
        }
        return DishResolutionResult.Success(
            DishResolution(
                dishName = draft.name,
                servingLabel = draft.servingLabel,
                servingGrams = servingGrams,
                totalGrams = totalGrams,
                components = resolved,
                total = total,
                per100g = per100g,
                kcalMin = min,
                kcalMax = max,
                sourceSummary = if (sources.size == 1) sources else setOf(NutritionSource.LOCAL_COMPOSITION, NutritionSource.AI_ESTIMATE),
                requiresEstimateConfirmation = hasAi,
                assumptions = draft.assumptions,
            ),
        )
    }

    fun scale(resolution: DishResolution, servingGrams: Double): DishResolution? {
        if (!servingGrams.isFinite() || servingGrams !in 1.0..2000.0) return null
        if (abs(servingGrams - resolution.servingGrams) < 0.05) return resolution
        val factor = servingGrams / resolution.servingGrams
        val components = resolution.components.map { component ->
            val grams = NutritionCalculator.round1(component.grams * factor).coerceAtLeast(0.1)
            if (grams !in StoredRecordLimits.DISH_COMPONENT_GRAMS) return null
            val kcalPer100g = component.nutrition.kcal * 100.0 / component.grams
            val proteinPer100g = component.nutrition.proteinG * 100.0 / component.grams
            val fatPer100g = component.nutrition.fatG * 100.0 / component.grams
            val carbsPer100g = component.nutrition.carbsG * 100.0 / component.grams
            component.copy(
                grams = grams,
                nutrition = NutritionCalculator.forEntry(
                    kcalPer100g,
                    proteinPer100g,
                    fatPer100g,
                    carbsPer100g,
                    grams,
                ),
            )
        }
        if (components.any { it.grams !in StoredRecordLimits.RECIPE_COMPONENT_GRAMS }) return null
        val scaledTotalGrams = NutritionCalculator.round1(resolution.totalGrams * factor)
        if (scaledTotalGrams !in StoredRecordLimits.DISH_TOTAL_GRAMS) return null
        val total = NutritionSnapshot(
            kcal = components.sumOf { it.nutrition.kcal },
            proteinG = NutritionCalculator.sumMacroG(components.map { it.nutrition.proteinG }),
            fatG = NutritionCalculator.sumMacroG(components.map { it.nutrition.fatG }),
            carbsG = NutritionCalculator.sumMacroG(components.map { it.nutrition.carbsG }),
        )
        return resolution.copy(
            servingLabel = "自定义份量",
            servingGrams = NutritionCalculator.round1(servingGrams),
            totalGrams = scaledTotalGrams,
            components = components,
            total = total,
            kcalMin = resolution.kcalMin * factor,
            kcalMax = resolution.kcalMax * factor,
        )
    }

    private fun exactResolution(draft: DishEstimateDraft, food: LocalFoodSnapshot, servingGrams: Double): DishResolutionResult {
        if (!validNutrition(food)) return DishResolutionResult.Rejected("本机菜品营养值无效")
        val snapshot = NutritionCalculator.forEntry(
            food.kcalPer100g,
            food.proteinPer100g,
            food.fatPer100g,
            food.carbsPer100g,
            servingGrams.coerceAtMost(2000.0),
        )
        return DishResolutionResult.Success(
            DishResolution(
                dishName = food.name,
                servingLabel = draft.servingLabel,
                servingGrams = servingGrams,
                totalGrams = servingGrams,
                components = listOf(ResolvedRecipeComponent(food.name, servingGrams, NutritionSource.LOCAL_DATABASE, food.id, snapshot)),
                total = snapshot,
                per100g = NutritionSnapshot(
                    kcal = food.kcalPer100g.roundToInt(),
                    proteinG = NutritionCalculator.round1(food.proteinPer100g),
                    fatG = NutritionCalculator.round1(food.fatPer100g),
                    carbsG = NutritionCalculator.round1(food.carbsPer100g),
                ),
                kcalMin = snapshot.kcal.toDouble(),
                kcalMax = snapshot.kcal.toDouble(),
                sourceSummary = setOf(NutritionSource.LOCAL_DATABASE),
                requiresEstimateConfirmation = false,
                assumptions = emptyList(),
            ),
        )
    }

    private fun per100g(total: NutritionSnapshot, grams: Double): NutritionSnapshot {
        val factor = 100.0 / grams
        return NutritionSnapshot(
            kcal = (total.kcal * factor).roundToInt(),
            proteinG = NutritionCalculator.round1(total.proteinG * factor),
            fatG = NutritionCalculator.round1(total.fatG * factor),
            carbsG = NutritionCalculator.round1(total.carbsG * factor),
        )
    }

    private fun validNutrition(food: LocalFoodSnapshot): Boolean =
        StoredRecordLimits.isValidStoredFoodNutrition(
            food.kcalPer100g,
            food.proteinPer100g,
            food.fatPer100g,
            food.carbsPer100g,
        )
}
