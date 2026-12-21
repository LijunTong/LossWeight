package com.joont.loseweight.domain.review

import com.joont.loseweight.domain.model.MealType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class NutritionAssessmentEvaluatorTest {
    private val date = LocalDate.of(2026, 2, 14)
    private val end = date.toEpochDay()

    private fun effectiveDay(
        offset: Long,
        kcal: Int = 1100,
        protein: Double = 60.0,
        fat: Double = 40.0,
        carbs: Double = 140.0,
    ): List<NutritionAssessmentMealLog> = listOf(
        NutritionAssessmentMealLog(end - offset, MealType.BREAKFAST, kcal / 2, protein / 2, fat / 2, carbs / 2),
        NutritionAssessmentMealLog(end - offset, MealType.LUNCH, kcal / 2, protein / 2, fat / 2, carbs / 2),
    )

    private fun input(logs: List<NutritionAssessmentMealLog>) = NutritionAssessmentInput(
        evaluationDate = date,
        targetKcal = 1500,
        targetProteinG = 83,
        targetFatG = 43,
        targetCarbsG = 205,
        mealLogs = logs,
    )

    @Test
    fun `没有记录时不输出任何营养平均值`() {
        val result = NutritionAssessmentEvaluator.assess(input(emptyList()))

        assertEquals(0, result.effectiveDietDays)
        assertFalse(result.dataSufficient)
        assertNull(result.averageKcal)
        assertNull(result.averageProteinG)
        assertNull(result.averageFatG)
        assertNull(result.averageCarbsG)
        assertNull(result.calorieDeltaKcal)
    }

    @Test
    fun `有效饮食日不足七天时只返回数据不足`() {
        val logs = (0L until 6L).flatMap { effectiveDay(it, kcal = 1100, protein = 60.0, fat = 40.0, carbs = 140.0) }

        val result = NutritionAssessmentEvaluator.assess(input(logs))

        assertEquals(6, result.effectiveDietDays)
        assertFalse(result.dataSufficient)
        assertNull(result.averageKcal)
        assertNull(result.averageProteinG)
        assertNull(result.proteinTargetDays)
        assertNull(result.requiredProteinTargetDays)
    }

    @Test
    fun `平均值只统计有效饮食日并计算目标差值`() {
        val effective = (0L until 7L).flatMap {
            effectiveDay(it, kcal = 1100, protein = 60.0, fat = 40.0, carbs = 140.0)
        }
        val incomplete = listOf(
            NutritionAssessmentMealLog(end - 7, MealType.SNACK, 1400, 100.0, 60.0, 150.0),
            NutritionAssessmentMealLog(end - 8, MealType.BREAKFAST, 1000, 80.0, 50.0, 100.0),
        )

        val result = NutritionAssessmentEvaluator.assess(input(effective + incomplete))

        assertEquals(7, result.effectiveDietDays)
        assertTrue(result.dataSufficient)
        assertEquals(1100.0, result.averageKcal!!, 0.0001)
        assertEquals(60.0, result.averageProteinG!!, 0.0001)
        assertEquals(40.0, result.averageFatG!!, 0.0001)
        assertEquals(140.0, result.averageCarbsG!!, 0.0001)
        assertEquals(-400.0, result.calorieDeltaKcal!!, 0.0001)
        assertEquals(-23.0, result.proteinDeltaG!!, 0.0001)
        assertEquals(-3.0, result.fatDeltaG!!, 0.0001)
        assertEquals(-65.0, result.carbsDeltaG!!, 0.0001)

        val reviewLogs = effective
            .filter { it.epochDay == end }
            .map { ReviewMealLog(it.epochDay, it.mealType, it.kcal, it.proteinG) }
        assertTrue(WeeklyReviewEvaluator.isEffectiveDietDay(reviewLogs, 1500))
        assertFalse(
            WeeklyReviewEvaluator.isEffectiveDietDay(
                listOf(ReviewMealLog(end, MealType.SNACK, 1400, 100.0)),
                1500,
            ),
        )
    }

    @Test
    fun `蛋白质达标天数和要求天数复用现有比例`() {
        val sevenGood = (0L until 7L).flatMap { effectiveDay(it, protein = 70.0) }
        val mixed = (0L until 7L).flatMap { offset ->
            effectiveDay(offset, protein = if (offset < 5L) 70.0 else 60.0)
        }

        val result = NutritionAssessmentEvaluator.assess(input(mixed))

        assertEquals(7, result.effectiveDietDays)
        assertEquals(5, result.proteinTargetDays)
        assertEquals(5, result.requiredProteinTargetDays)
        assertEquals(
            WeeklyReviewEvaluator.PROTEIN_TARGET_DAY_RATIO,
            0.60,
            0.0001,
        )
        assertEquals(
            WeeklyReviewEvaluator.EFFECTIVE_PROTEIN_RATIO,
            0.80,
            0.0001,
        )
        assertEquals(7, NutritionAssessmentEvaluator.assess(input(sevenGood)).proteinTargetDays)
    }

    @Test
    fun `当前计划开始前的有效日志不计入计划内评估`() {
        val planStart = date.minusDays(2)
        val logs = (0L..13L).flatMap { effectiveDay(it) }

        val result = NutritionAssessmentEvaluator.assess(
            input(logs).copy(planStartDate = planStart),
        )

        assertEquals(3, result.effectiveDietDays)
        assertFalse(result.dataSufficient)
    }
}
