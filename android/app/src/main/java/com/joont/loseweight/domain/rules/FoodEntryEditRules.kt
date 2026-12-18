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
}
