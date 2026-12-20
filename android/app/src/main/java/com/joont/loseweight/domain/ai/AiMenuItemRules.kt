package com.joont.loseweight.domain.ai

import com.joont.loseweight.domain.rules.NutritionCalculator

data class AiMenuItemValues(
    val name: String,
    val kcalPer100g: Double,
    val proteinPer100g: Double,
    val fatPer100g: Double,
    val carbsPer100g: Double,
    val portionGrams: Double,
)

object AiMenuItemRules {
    fun fromDraft(draft: FoodDraft): AiMenuItemValues? {
        val name = draft.name.trim()
        val grams = draft.grams ?: return null
        val kcal = draft.kcal ?: return null
        val protein = draft.proteinG ?: return null
        val fat = draft.fatG ?: return null
        val carbs = draft.carbsG ?: return null
        if (
            name.isBlank() || !NutritionCalculator.isValidGrams(grams) ||
            listOf(kcal, protein, fat, carbs).any { !it.isFinite() || it < 0.0 }
        ) {
            return null
        }
        val factor = 100.0 / grams
        return AiMenuItemValues(
            name = name,
            kcalPer100g = NutritionCalculator.round1(kcal * factor),
            proteinPer100g = NutritionCalculator.round1(protein * factor),
            fatPer100g = NutritionCalculator.round1(fat * factor),
            carbsPer100g = NutritionCalculator.round1(carbs * factor),
            portionGrams = grams.coerceIn(1.0, 2000.0),
        )
    }
}
