package com.joont.loseweight.domain.rules

import com.joont.loseweight.domain.model.MealType
import com.joont.loseweight.domain.model.NutritionSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FoodEntryEditRulesTest {
    private fun evaluate(
        meal: String = "LUNCH",
        grams: Double = 150.0,
        originalGrams: Double = 100.0,
        originalPortionLabel: String? = "1 块",
    ) = FoodEntryEditRules.evaluate(
        meal = meal,
        grams = grams,
        originalGrams = originalGrams,
        originalPortionLabel = originalPortionLabel,
        kcalPer100g = 165.0,
        proteinPer100g = 31.0,
        fatPer100g = 3.6,
        carbsPer100g = 0.0,
    )

    @Test
    fun `改克数会按每百克基准重算快照并清除旧份量标记`() {
        val result = evaluate() as FoodEntryEditValidation.Valid
        assertEquals(MealType.LUNCH, result.mealType)
        assertEquals(248, result.snapshot.kcal)
        assertEquals(46.5, result.snapshot.proteinG, 0.0001)
        assertEquals(5.4, result.snapshot.fatG, 0.0001)
        assertEquals(0.0, result.snapshot.carbsG, 0.0001)
        assertNull(result.portionLabel)
    }

    @Test
    fun `只改餐次时保留份量标记和原快照`() {
        val result = evaluate(meal = "DINNER", grams = 100.0) as FoodEntryEditValidation.Valid
        assertEquals(MealType.DINNER, result.mealType)
        assertEquals(165, result.snapshot.kcal)
        assertEquals(31.0, result.snapshot.proteinG, 0.0001)
        assertEquals(3.6, result.snapshot.fatG, 0.0001)
        assertEquals("1 块", result.portionLabel)
    }

    @Test
    fun `克数边界包含一克和两千克`() {
        listOf(1.0, 2000.0).forEach { grams ->
            assertTrue(evaluate(grams = grams) is FoodEntryEditValidation.Valid)
        }
        listOf(0.9, 2000.1, Double.NaN, Double.POSITIVE_INFINITY).forEach { grams ->
            val result = evaluate(grams = grams)
            assertEquals("份量需在 1–2000 克之间。", (result as FoodEntryEditValidation.Invalid).message)
        }
    }

    @Test
    fun `餐次必须属于四类餐次之一`() {
        listOf("", "breakfast", "MIDNIGHT").forEach { meal ->
            val result = evaluate(meal = meal)
            assertEquals("请选择早餐、午餐、晚餐或加餐。", (result as FoodEntryEditValidation.Invalid).message)
        }
    }

    @Test
    fun `宏量按一位小数与热量按整数分别舍入`() {
        val result = FoodEntryEditRules.evaluate(
            meal = "BREAKFAST", grams = 150.0, originalGrams = 150.0, originalPortionLabel = "1 碗",
            kcalPer100g = 86.6, proteinPer100g = 7.26, fatPer100g = 3.14, carbsPer100g = 5.55,
        ) as FoodEntryEditValidation.Valid
        assertEquals(130, result.snapshot.kcal)
        assertEquals(10.9, result.snapshot.proteinG, 0.0001)
        assertEquals(4.7, result.snapshot.fatG, 0.0001)
        assertEquals(8.3, result.snapshot.carbsG, 0.0001)
        assertEquals("1 碗", result.portionLabel)
    }

    @Test
    fun `未入库食物只改餐次时保留原快照和份量标记`() {
        val original = NutritionSnapshot(kcal = 520, proteinG = 22.0, fatG = 36.0, carbsG = 28.0)
        val result = FoodEntryEditRules.evaluateFromRecordedSnapshot(
            meal = "DINNER", grams = 200.0, originalGrams = 200.0,
            originalPortionLabel = "1 份", recorded = original,
        ) as FoodEntryEditValidation.Valid

        assertEquals(MealType.DINNER, result.mealType)
        assertEquals(original, result.snapshot)
        assertEquals("1 份", result.portionLabel)
    }

    @Test
    fun `未入库食物改克数时按原快照折算并重算营养`() {
        val original = NutritionSnapshot(kcal = 520, proteinG = 22.0, fatG = 36.0, carbsG = 28.0)
        val result = FoodEntryEditRules.evaluateFromRecordedSnapshot(
            meal = "LUNCH", grams = 150.0, originalGrams = 200.0,
            originalPortionLabel = "1 份", recorded = original,
        ) as FoodEntryEditValidation.Valid

        assertEquals(MealType.LUNCH, result.mealType)
        assertEquals(390, result.snapshot.kcal)
        assertEquals(16.5, result.snapshot.proteinG, 0.0001)
        assertEquals(27.0, result.snapshot.fatG, 0.0001)
        assertEquals(21.0, result.snapshot.carbsG, 0.0001)
        assertNull(result.portionLabel)
    }

    @Test
    fun `未入库食物同时改餐次和克数时沿用份量边界与餐次校验`() {
        val original = NutritionSnapshot(kcal = 333, proteinG = 20.5, fatG = 9.4, carbsG = 42.1)
        listOf(1.0, 2000.0).forEach { grams ->
            val result = FoodEntryEditRules.evaluateFromRecordedSnapshot(
                meal = "SNACK", grams = grams, originalGrams = 300.0,
                originalPortionLabel = null, recorded = original,
            )
            assertTrue(result is FoodEntryEditValidation.Valid)
        }
        listOf(0.9, 2000.1, Double.NaN, Double.POSITIVE_INFINITY).forEach { grams ->
            val result = FoodEntryEditRules.evaluateFromRecordedSnapshot(
                meal = "BREAKFAST", grams = grams, originalGrams = 300.0,
                originalPortionLabel = null, recorded = original,
            )
            assertEquals("份量需在 1–2000 克之间。", (result as FoodEntryEditValidation.Invalid).message)
        }
        val invalidMeal = FoodEntryEditRules.evaluateFromRecordedSnapshot(
            meal = "MIDNIGHT", grams = 300.0, originalGrams = 300.0,
            originalPortionLabel = null, recorded = original,
        ) as FoodEntryEditValidation.Invalid
        assertEquals("请选择早餐、午餐、晚餐或加餐。", invalidMeal.message)
    }
}
