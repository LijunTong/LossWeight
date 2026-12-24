package com.joont.loseweight.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class BatchIntakePreviewTest {
    private fun food(id: String, kcal: Int, protein: Double, fat: Double, carbs: Double) = BatchDraftFood(
        id = id,
        kcalPer100g = kcal.toDouble(),
        proteinPer100g = protein,
        fatPer100g = fat,
        carbsPer100g = carbs,
    )

    @Test
    fun `输入被逐字删除到空或出现非法克数时该项预览为零且不影响其他项`() {
        val foods = listOf(food("a", 185, 5.5, 5.0, 30.0), food("b", 115, 5.0, 2.0, 18.0))

        assertEquals(0, batchDraftKcal(foods, mapOf("a" to "", "b" to "")))
        assertEquals(0, batchDraftKcal(foods, mapOf("a" to "0", "b" to "2001")))
        assertEquals(463, batchDraftKcal(foods, mapOf("a" to "250", "b" to "")))
    }

    @Test
    fun `有效克数沿用同一营养计算与四舍五入`() {
        val foods = listOf(food("a", 185, 5.5, 5.0, 30.0), food("b", 115, 5.0, 2.0, 18.0))

        assertEquals(664, batchDraftKcal(foods, mapOf("a" to "250", "b" to "175")))
    }
}
