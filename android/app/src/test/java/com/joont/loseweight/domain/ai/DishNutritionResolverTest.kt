package com.joont.loseweight.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DishNutritionResolverTest {
    private val foods = listOf(
        LocalFoodSnapshot("noodles", "面条", 140.0, 5.0, 1.0, 28.0),
        LocalFoodSnapshot("sauce", "肉酱", 200.0, 12.0, 14.0, 7.0),
    )

    @Test
    fun `精确本机条目优先并忽略AI总热量`() {
        val existing = LocalFoodSnapshot("zhajiang", "炸酱面", 150.0, 8.0, 6.0, 18.0)
        val draft = DishEstimateDraft(
            name = "炸酱面",
            servingGrams = 400.0,
            totalGrams = 400.0,
            components = listOf(RecipeComponentDraft("炸酱面", 400.0)),
            kcalMin = 999.0,
            kcalMax = 1200.0,
        )
        val result = DishNutritionResolver.resolve(draft, foods, existing) as DishResolutionResult.Success
        assertEquals(600, result.resolution.total.kcal)
        assertEquals(NutritionSource.LOCAL_DATABASE, result.resolution.sourceSummary.single())
        assertFalse(result.resolution.requiresEstimateConfirmation)
    }

    @Test
    fun `全部本机组成时逐项计算并生成每百克`() {
        val draft = DishEstimateDraft(
            name = "炸酱面",
            servingLabel = "1 碗",
            servingGrams = 370.0,
            totalGrams = 370.0,
            components = listOf(
                RecipeComponentDraft("面条", 220.0, matchedFoodId = "noodles"),
                RecipeComponentDraft("肉酱", 150.0, matchedFoodId = "sauce"),
            ),
        )
        val result = DishNutritionResolver.resolve(draft, foods) as DishResolutionResult.Success
        val totals = result.resolution.total
        assertEquals(608, totals.kcal)
        assertEquals(29.0, totals.proteinG, 0.0)
        assertEquals(23.2, totals.fatG, 0.0)
        assertEquals(72.1, totals.carbsG, 0.0)
        assertEquals(164, result.resolution.per100g.kcal)
        assertEquals(NutritionSource.LOCAL_COMPOSITION, result.resolution.sourceSummary.single())
    }

    @Test
    fun `部分未匹配时只对缺项使用AI估算并标记混合来源`() {
        val draft = DishEstimateDraft(
            name = "炸酱面",
            servingLabel = "1 碗",
            servingGrams = 390.0,
            totalGrams = 390.0,
            components = listOf(
                RecipeComponentDraft("面条", 220.0, matchedFoodId = "noodles"),
                RecipeComponentDraft("肉酱", 150.0, matchedFoodId = "sauce"),
                RecipeComponentDraft(
                    "花生碎",
                    20.0,
                    estimatedKcalPer100g = 567.0,
                    estimatedProteinPer100g = 25.8,
                    estimatedFatPer100g = 49.2,
                    estimatedCarbsPer100g = 16.1,
                ),
            ),
            kcalMin = 680.0,
            kcalMax = 760.0,
        )
        val result = DishNutritionResolver.resolve(draft, foods) as DishResolutionResult.Success
        assertTrue(result.resolution.sourceSummary.contains(NutritionSource.LOCAL_COMPOSITION))
        assertTrue(result.resolution.sourceSummary.contains(NutritionSource.AI_ESTIMATE))
        assertEquals(721, result.resolution.total.kcal)
        assertEquals(680.0, result.resolution.kcalMin!!, 0.0)
        assertEquals(760.0, result.resolution.kcalMax!!, 0.0)
        assertTrue(result.resolution.requiresEstimateConfirmation)
    }

    @Test
    fun `份量缺失或异常营养值被拒绝`() {
        val missingGrams = DishEstimateDraft(
            name = "面",
            totalGrams = 300.0,
            components = listOf(RecipeComponentDraft("面条", null, matchedFoodId = "noodles")),
        )
        assertTrue(DishNutritionResolver.resolve(missingGrams, foods) is DishResolutionResult.Rejected)

        val negative = DishEstimateDraft(
            name = "面",
            totalGrams = 300.0,
            components = listOf(RecipeComponentDraft("未知", 100.0, estimatedKcalPer100g = -1.0)),
        )
        assertTrue(DishNutritionResolver.resolve(negative, foods) is DishResolutionResult.Rejected)

        val zero = DishEstimateDraft(
            name = "面",
            totalGrams = 0.0,
            components = listOf(RecipeComponentDraft("面条", 100.0, matchedFoodId = "noodles")),
        )
        assertTrue(DishNutritionResolver.resolve(zero, foods) is DishResolutionResult.Rejected)
    }

    @Test
    fun `菜品份量可缩放且营养与范围同步变化`() {
        val draft = DishEstimateDraft(
            name = "炸酱面",
            servingLabel = "1 碗",
            servingGrams = 370.0,
            totalGrams = 370.0,
            components = listOf(
                RecipeComponentDraft("面条", 220.0, matchedFoodId = "noodles"),
                RecipeComponentDraft("肉酱", 150.0, matchedFoodId = "sauce"),
            ),
        )
        val base = (DishNutritionResolver.resolve(draft, foods) as DishResolutionResult.Success).resolution

        val scaled = DishNutritionResolver.scale(base, 555.0)!!

        assertEquals("自定义份量", scaled.servingLabel)
        assertEquals(555.0, scaled.servingGrams, 0.0)
        assertEquals(912, scaled.total.kcal)
        assertEquals(43.5, scaled.total.proteinG, 0.0)
        assertEquals(555.0, scaled.totalGrams, 0.0)
        assertEquals(1.5, scaled.kcalMin / base.kcalMin, 0.0)
        assertNull(DishNutritionResolver.scale(base, 0.0))
        assertNull(DishNutritionResolver.scale(base, 2001.0))
    }

    @Test
    fun `份量总克数和每百克营养超出可保存范围时拒绝且缩放不越界`() {
        val tooBigServing = DishEstimateDraft(
            name = "面",
            servingGrams = 2001.0,
            totalGrams = 300.0,
            components = listOf(RecipeComponentDraft("面条", 100.0, matchedFoodId = "noodles")),
        )
        assertTrue(DishNutritionResolver.resolve(tooBigServing, foods) is DishResolutionResult.Rejected)

        val hugeTotal = DishEstimateDraft(
            name = "面",
            servingGrams = 100.0,
            totalGrams = 100001.0,
            components = listOf(RecipeComponentDraft("面条", 100.0, matchedFoodId = "noodles")),
        )
        assertTrue(DishNutritionResolver.resolve(hugeTotal, foods) is DishResolutionResult.Rejected)

        val dense = DishEstimateDraft(
            name = "面",
            servingGrams = 1.0,
            totalGrams = 1.0,
            components = listOf(RecipeComponentDraft("面条", 2000.0, matchedFoodId = "noodles")),
        )
        assertTrue(DishNutritionResolver.resolve(dense, foods) is DishResolutionResult.Rejected)

        val tooHeavy = DishEstimateDraft(
            name = "面",
            servingGrams = 1.0,
            totalGrams = 5000.0,
            components = listOf(RecipeComponentDraft("面条", 5000.0, matchedFoodId = "noodles")),
        )
        assertTrue(DishNutritionResolver.resolve(tooHeavy, foods) is DishResolutionResult.Rejected)

        val base = (
            DishNutritionResolver.resolve(
                DishEstimateDraft(
                    name = "面",
                    servingGrams = 1.0,
                    totalGrams = 2.0,
                    components = listOf(RecipeComponentDraft("面条", 2.0, matchedFoodId = "noodles")),
                ),
                foods,
            ) as DishResolutionResult.Success
        ).resolution
        assertNull(DishNutritionResolver.scale(base, 2000.0))
    }
}
