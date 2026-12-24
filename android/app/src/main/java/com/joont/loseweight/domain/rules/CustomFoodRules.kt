package com.joont.loseweight.domain.rules

import com.joont.loseweight.domain.model.FoodIcon
import kotlin.math.roundToInt

data class CustomFoodDraft(
    val name: String,
    val kcalPer100g: String,
    val proteinPer100g: String,
    val fatPer100g: String,
    val carbsPer100g: String,
    val portionLabel: String,
    val portionGrams: String,
    val icon: FoodIcon = FoodIcon.DEFAULT,
)

data class CustomFoodValues(
    val name: String,
    val kcalPer100g: Double,
    val proteinPer100g: Double,
    val fatPer100g: Double,
    val carbsPer100g: Double,
    val portionLabel: String,
    val portionGrams: Double,
    val icon: FoodIcon = FoodIcon.DEFAULT,
)

sealed interface CustomFoodValidation {
    data class Valid(val values: CustomFoodValues) : CustomFoodValidation
    data class Invalid(val message: String) : CustomFoodValidation
}

object CustomFoodRules {
    const val MAX_NAME_LENGTH = 30
    const val MAX_PORTION_LABEL_LENGTH = 16

    fun validate(draft: CustomFoodDraft): CustomFoodValidation {
        val name = cleanText(draft.name)
        if (name.isEmpty()) return CustomFoodValidation.Invalid("给这种食物起个名字吧。")
        if (name.length > MAX_NAME_LENGTH) return CustomFoodValidation.Invalid("食物名称最多 $MAX_NAME_LENGTH 个字。")

        val kcal = draft.kcalPer100g.trim().toDoubleOrNull()
        if (kcal == null || !kcal.isFinite()) return CustomFoodValidation.Invalid("请填写每 100 g 的热量（0–900 kcal）。")
        if (kcal !in 0.0..900.0) return CustomFoodValidation.Invalid("每 100 g 的热量需在 0–900 kcal 之间。")

        val protein = draft.proteinPer100g.trim().toDoubleOrNull()
        val fat = draft.fatPer100g.trim().toDoubleOrNull()
        val carbs = draft.carbsPer100g.trim().toDoubleOrNull()
        if (protein == null || fat == null || carbs == null || !protein.isFinite() || !fat.isFinite() || !carbs.isFinite()) {
            return CustomFoodValidation.Invalid("请填写每 100 g 的蛋白质、脂肪和碳水含量。")
        }
        if (protein !in 0.0..100.0 || fat !in 0.0..100.0 || carbs !in 0.0..100.0) {
            return CustomFoodValidation.Invalid("每 100 g 的蛋白质、脂肪、碳水需分别在 0–100 g 之间。")
        }

        val portionLabel = cleanText(draft.portionLabel)
        if (portionLabel.isEmpty()) return CustomFoodValidation.Invalid("给常用份量起个名字，例如“1 杯”。")
        if (portionLabel.length > MAX_PORTION_LABEL_LENGTH) return CustomFoodValidation.Invalid("份量名称最多 $MAX_PORTION_LABEL_LENGTH 个字。")
        val portionGrams = draft.portionGrams.trim().toDoubleOrNull()
        if (portionGrams == null || !portionGrams.isFinite() || portionGrams !in 1.0..2000.0) {
            return CustomFoodValidation.Invalid("一份的克数需在 1–2000 g 之间。")
        }

        return CustomFoodValidation.Valid(
            CustomFoodValues(
                name = name,
                kcalPer100g = kcal.roundToInt().toDouble(),
                proteinPer100g = NutritionCalculator.round1(protein),
                fatPer100g = NutritionCalculator.round1(fat),
                carbsPer100g = NutritionCalculator.round1(carbs),
                portionLabel = portionLabel,
                portionGrams = NutritionCalculator.round1(portionGrams),
                icon = draft.icon,
            ),
        )
    }

    private fun cleanText(raw: String): String = raw.trim().replace(Regex("\\s+"), " ")
}
