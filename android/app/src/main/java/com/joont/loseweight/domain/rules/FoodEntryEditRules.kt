package com.joont.loseweight.domain.rules

import com.joont.loseweight.domain.model.MealType
import com.joont.loseweight.domain.model.NutritionSnapshot

sealed interface FoodEntryEditValidation {
    data class Valid(
        val mealType: MealType,
        val snapshot: NutritionSnapshot,
        val portionLabel: String?,
    ) : FoodEntryEditValidation

    data class Invalid(val message: String) : FoodEntryEditValidation
}

object FoodEntryEditRules {
    fun evaluate(
        meal: String,
        grams: Double,
        originalGrams: Double,
        originalPortionLabel: String?,
        kcalPer100g: Double,
        proteinPer100g: Double,
        fatPer100g: Double,
        carbsPer100g: Double,
    ): FoodEntryEditValidation {
        val mealType = MealType.entries.firstOrNull { it.name == meal }
            ?: return FoodEntryEditValidation.Invalid("请选择早餐、午餐、晚餐或加餐。")
        if (!NutritionCalculator.isValidGrams(grams)) {
            return FoodEntryEditValidation.Invalid("份量需在 1–2000 克之间。")
        }
        val snapshot = NutritionCalculator.forEntry(kcalPer100g, proteinPer100g, fatPer100g, carbsPer100g, grams)
        val portionLabel = if (grams == originalGrams) originalPortionLabel else null
        return FoodEntryEditValidation.Valid(mealType, snapshot, portionLabel)
    }

    /**
     * 未入库的 AI 估算食物没有可重新查询的每百克资料，只能用记录保存的营养快照折算。
     * 克数不变时原样保留快照；改克数时从原快照还原每百克基准，再走同一个 forEntry 重算与舍入。
     */
    fun evaluateFromRecordedSnapshot(
        meal: String,
        grams: Double,
        originalGrams: Double,
        originalPortionLabel: String?,
        recorded: NutritionSnapshot,
    ): FoodEntryEditValidation {
        val mealType = MealType.entries.firstOrNull { it.name == meal }
            ?: return FoodEntryEditValidation.Invalid("请选择早餐、午餐、晚餐或加餐。")
        if (!NutritionCalculator.isValidGrams(grams)) {
            return FoodEntryEditValidation.Invalid("份量需在 1–2000 克之间。")
        }
        val recordedValues = listOf(recorded.kcal.toDouble(), recorded.proteinG, recorded.fatG, recorded.carbsG)
        if (!NutritionCalculator.isValidGrams(originalGrams) || recordedValues.any { !it.isFinite() || it < 0.0 }) {
            return FoodEntryEditValidation.Invalid("原始营养快照已不可用，无法可靠地重算。")
        }
        val snapshot = if (grams == originalGrams) {
            recorded
        } else {
            val per100Factor = 100.0 / originalGrams
            NutritionCalculator.forEntry(
                recorded.kcal * per100Factor,
                recorded.proteinG * per100Factor,
                recorded.fatG * per100Factor,
                recorded.carbsG * per100Factor,
                grams,
            )
        }
        val portionLabel = if (grams == originalGrams) originalPortionLabel else null
        return FoodEntryEditValidation.Valid(mealType, snapshot, portionLabel)
    }
}
