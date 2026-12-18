package com.joont.loseweight.domain.rules

import com.joont.loseweight.domain.model.NutritionSnapshot

object NutritionCalculator {
    const val MIN_GRAMS = 1.0
    const val MAX_GRAMS = 2000.0

    fun isValidGrams(grams: Double): Boolean = grams.isFinite() && grams in MIN_GRAMS..MAX_GRAMS

    fun round1(value: Double): Double = kotlin.math.floor(value * 10.0 + 0.5 + 1e-9) / 10.0

    fun forEntry(
        kcalPer100g: Double,
        proteinPer100g: Double,
        fatPer100g: Double,
        carbsPer100g: Double,
        grams: Double,
    ): NutritionSnapshot {
        require(isValidGrams(grams)) { "份量需在 1–2000 g 之间" }
        return NutritionSnapshot(
            kcal = kotlin.math.floor(kcalPer100g * grams / 100.0 + 0.5 + 1e-9).toInt(),
            proteinG = round1(proteinPer100g * grams / 100.0),
            fatG = round1(fatPer100g * grams / 100.0),
            carbsG = round1(carbsPer100g * grams / 100.0),
        )
    }

    fun sumKcal(entries: Iterable<NutritionSnapshot>): Int = entries.sumOf { it.kcal }

    fun sumMacroG(values: Iterable<Double>): Double = kotlin.math.floor((values.sum() + 1e-9) * 10.0 + 0.5) / 10.0

    fun macroRatio(consumed: Double, target: Double): Float {
        if (!target.isFinite() || target <= 0.0) return 0f
        return (consumed / target).toFloat().coerceIn(0f, 1f)
    }
}
