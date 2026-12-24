package com.joont.loseweight.ui

import com.joont.loseweight.domain.rules.NutritionCalculator

internal data class BatchDraftFood(
    val id: String,
    val kcalPer100g: Double,
    val proteinPer100g: Double,
    val fatPer100g: Double,
    val carbsPer100g: Double,
)

internal fun batchDraftKcal(
    foods: List<BatchDraftFood>,
    gramsByFoodId: Map<String, String?>,
): Int = foods.sumOf { item ->
    val grams = gramsByFoodId[item.id]?.toDoubleOrNull()
    if (grams == null || !NutritionCalculator.isValidGrams(grams)) {
        0
    } else {
        NutritionCalculator.forEntry(
            item.kcalPer100g,
            item.proteinPer100g,
            item.fatPer100g,
            item.carbsPer100g,
            grams,
        ).kcal
    }
}
