package com.joont.loseweight.domain.rules

import com.joont.loseweight.domain.model.MealType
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
}
