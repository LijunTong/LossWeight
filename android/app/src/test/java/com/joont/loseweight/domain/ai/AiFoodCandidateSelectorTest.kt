package com.joont.loseweight.domain.ai

import com.joont.loseweight.domain.rules.NutritionCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiFoodCandidateSelectorTest {
    private fun source(
        id: String,
        name: String = id,
        grams: Double = 100.0,
        kcal: Double = 120.0,
        protein: Double = 20.0,
        fat: Double = 5.0,
        carbs: Double = 2.0,
        favorite: Boolean = false,
        mealRank: Int = 0,
        usageCount: Int = 0,
    ) = AiFoodCandidateSource(
        foodId = id,
        name = name,
        portionLabel = "一份",
        defaultGrams = grams,
        kcalPer100g = kcal,
        proteinPer100g = protein,
        fatPer100g = fat,
        carbsPer100g = carbs,
        favorite = favorite,
        mealRank = mealRank,
        usageCount = usageCount,
    )

    @Test
    fun `最多返回五个并保持调用方顺序`() {
        val sources = (1..7).map { source("food-$it", name = "食物$it") }

        val result = AiFoodCandidateSelector.select(sources, emptySet())

        assertEquals(listOf("c1", "c2", "c3", "c4", "c5"), result.publicCandidates.map { it.candidateId })
        assertEquals(listOf("食物1", "食物2", "食物3", "食物4", "食物5"), result.publicCandidates.map { it.name })
        assertEquals("food-1", result.foodIdsByCandidateId["c1"])
    }

    @Test
    fun `过滤非法重复和明确避让食物`() {
        val sources = listOf(
            source("bad-grams", grams = 0.0),
            source("bad-kcal", kcal = Double.NaN),
            source("bad-protein", protein = -1.0),
            source("bad-fat", fat = Double.POSITIVE_INFINITY),
            source("bad-carbs", carbs = -0.1),
            source("avoided"),
            source("ok"),
            source("ok", name = "重复"),
            source("", name = "空ID"),
            source("blank-name", name = " "),
        )

        val result = AiFoodCandidateSelector.select(sources, setOf("avoided"))

        assertEquals(listOf("ok"), result.publicCandidates.map { it.name })
        assertEquals(1, result.foodIdsByCandidateId.size)
    }

    @Test
    fun `候选营养统一调用现有记录计算器`() {
        val value = source("chicken", name = "鸡胸肉", grams = 150.0, kcal = 165.0, protein = 31.0, fat = 3.6, carbs = 0.0)
        val expected = NutritionCalculator.forEntry(165.0, 31.0, 3.6, 0.0, 150.0)

        val candidate = AiFoodCandidateSelector.select(listOf(value), emptySet()).publicCandidates.single()

        assertEquals(expected.kcal, candidate.kcal)
        assertEquals(expected.proteinG, candidate.proteinG, 0.0)
        assertEquals(expected.fatG, candidate.fatG, 0.0)
        assertEquals(expected.carbsG, candidate.carbsG, 0.0)
    }

    @Test
    fun `给模型的候选 JSON 不含内部食物 ID`() {
        val result = AiFoodCandidateSelector.select(listOf(source("internal-food-id", name = "鸡胸肉")), emptySet())
        val json = result.toPromptJson()

        assertTrue(json.contains("\"candidateId\":\"c1\""))
        assertTrue(json.contains("\"name\":\"鸡胸肉\""))
        assertFalse(json.contains("internal-food-id"))
        assertFalse(json.contains("foodId"))
    }

    @Test
    fun `只有下一餐且显式开启时才生成候选`() {
        val sources = listOf(source("ok"))

        assertNull(AiFoodCandidateSelector.selectForTask(AiInsightTask.WEIGHT_TREND, true, sources, emptySet()))
        assertNull(AiFoodCandidateSelector.selectForTask(AiInsightTask.NEXT_MEAL, false, sources, emptySet()))
        assertEquals(
            1,
            AiFoodCandidateSelector.selectForTask(AiInsightTask.NEXT_MEAL, true, sources, emptySet())!!
                .publicCandidates.size,
        )
    }
}
