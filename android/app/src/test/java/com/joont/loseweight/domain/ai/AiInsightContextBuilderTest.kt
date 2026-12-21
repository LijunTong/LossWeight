package com.joont.loseweight.domain.ai

import com.joont.loseweight.domain.model.MealType
import com.joont.loseweight.domain.review.NutritionAssessment
import com.joont.loseweight.domain.review.ReviewAdvice
import com.joont.loseweight.domain.review.ReviewEvidence
import com.joont.loseweight.domain.review.RuleCode
import com.joont.loseweight.domain.rules.WeightReading
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AiInsightContextBuilderTest {
    private val today = LocalDate.of(2026, 2, 14)
    private val end = today.toEpochDay()
    private val plan = AiInsightPlanFacts(
        targetKcal = 1500,
        proteinG = 83,
        fatG = 43,
        carbsG = 205,
        startEpochDay = end - 20,
        reviewDue = true,
    )

    private val sufficientAssessment = NutritionAssessment(
        effectiveDietDays = 8,
        dataSufficient = true,
        averageKcal = 1450.0,
        averageProteinG = 68.0,
        averageFatG = 41.0,
        averageCarbsG = 190.0,
        calorieDeltaKcal = -50.0,
        proteinDeltaG = -15.0,
        fatDeltaG = -2.0,
        carbsDeltaG = -15.0,
        proteinTargetDays = 3,
        requiredProteinTargetDays = 5,
    )

    @Test
    fun `没有记录时不生成假零值和稳定体重`() {
        val context = AiInsightContextBuilder.build(
            AiInsightContextInput(
                plan = plan,
                today = AiInsightTodayFacts(),
                weightReadings = emptyList(),
                review = null,
                nutritionAssessment = null,
                nextStep = null,
            ),
            AiInsightTask.NEXT_MEAL,
            today,
        )

        val ids = context.facts.map { it.id }
        assertTrue("plan.target.kcal" in ids)
        assertFalse("today.intake.kcal" in ids)
        assertFalse("today.water.ml" in ids)
        assertFalse("weight.latest.kg" in ids)
        assertFalse("weight.change_7d.kg" in ids)
    }

    @Test
    fun `超额和运动分钟存在时剩余不被运动抵扣`() {
        val context = AiInsightContextBuilder.build(
            AiInsightContextInput(
                plan = plan,
                today = AiInsightTodayFacts(
                    consumedKcal = 1600,
                    proteinG = 70.0,
                    recordedMeals = setOf(MealType.BREAKFAST, MealType.LUNCH),
                    waterMl = 250,
                    exerciseMinutes = 120,
                ),
            ),
            AiInsightTask.NEXT_MEAL,
            today,
        )

        assertEquals(0.0, context.fact("today.remaining.kcal")!!.numberValue!!, 0.0)
        assertEquals(100.0, context.fact("today.over.kcal")!!.numberValue!!, 0.0)
        assertEquals(120.0, context.fact("today.exercise.min")!!.numberValue!!, 0.0)
        assertEquals(0.0, context.fact("today.remaining.kcal")!!.numberValue!!, 0.0)
    }

    @Test
    fun `营养平均值不足时只发送缺失状态`() {
        val insufficient = sufficientAssessment.copy(
            effectiveDietDays = 4,
            dataSufficient = false,
            averageKcal = null,
            averageProteinG = null,
            averageFatG = null,
            averageCarbsG = null,
            calorieDeltaKcal = null,
            proteinDeltaG = null,
            fatDeltaG = null,
            carbsDeltaG = null,
            proteinTargetDays = null,
            requiredProteinTargetDays = null,
        )
        val context = AiInsightContextBuilder.build(
            AiInsightContextInput(
                plan = plan,
                nutritionAssessment = insufficient,
                nextStep = NextStepDecision(
                    focus = NextStepFocus.TRACKING,
                    reasonCode = "INSUFFICIENT_DIET_DATA",
                    assessment = insufficient,
                    reviewRuleCode = RuleCode.INSUFFICIENT_DATA,
                    planProposalExists = false,
                ),
            ),
            AiInsightTask.NEXT_STEP,
            today,
        )

        assertEquals(4.0, context.fact("nutrition.effective_diet_days_14")!!.numberValue!!, 0.0)
        assertEquals(false, context.fact("nutrition.data_sufficient")!!.flagValue)
        assertFalse(context.facts.any { it.id.startsWith("nutrition.avg_") || it.id.contains("delta") })
        assertEquals("TRACKING", context.fact("next.focus")!!.codes.single())
    }

    @Test
    fun `下一步只发送评估策略事实而不夹带今日水和餐次`() {
        val review = advice(RuleCode.PROTEIN_FIRST)
        val next = NextStepDecision(
            focus = NextStepFocus.PROTEIN_FIRST,
            reasonCode = "PROTEIN_FIRST",
            assessment = sufficientAssessment,
            reviewRuleCode = RuleCode.PROTEIN_FIRST,
            planProposalExists = false,
        )
        val context = AiInsightContextBuilder.build(
            AiInsightContextInput(
                plan = plan,
                today = AiInsightTodayFacts(
                    consumedKcal = 800,
                    recordedMeals = setOf(MealType.BREAKFAST),
                    waterMl = 500,
                    exerciseMinutes = 30,
                ),
                nutritionAssessment = sufficientAssessment,
                review = review,
                nextStep = next,
            ),
            AiInsightTask.NEXT_STEP,
            today,
        )

        val ids = context.facts.map { it.id }
        assertTrue("next.focus" in ids)
        assertTrue("nutrition.avg_kcal_effective" in ids)
        assertEquals(1450.0, context.fact("nutrition.avg_kcal_effective")!!.numberValue!!, 0.0)
        assertEquals(-50.0, context.fact("nutrition.kcal_delta_target")!!.numberValue!!, 0.0)
        assertFalse("today.meals" in ids)
        assertFalse("today.water.ml" in ids)
        assertFalse("today.exercise.min" in ids)
        assertEquals("PROTEIN_FIRST", context.fact("review.rule_code")!!.codes.single())
        assertFalse(context.fact("review.plan_proposal_exists")!!.flagValue!!)
    }

    @Test
    fun `体重任务只使用称重事实且添加新称重后事实变化`() {
        val readings = (-13L..-7L).map { WeightReading(end + it, 61.0) } +
            (-6L..0L).map { WeightReading(end + it, 60.4) }
        val first = AiInsightContextBuilder.build(
            AiInsightContextInput(weightReadings = readings),
            AiInsightTask.WEIGHT_TREND,
            today,
        )
        val updatedReadings = readings.filterNot { it.epochDay == end } + WeightReading(end, 60.0)
        val second = AiInsightContextBuilder.build(
            AiInsightContextInput(weightReadings = updatedReadings),
            AiInsightTask.WEIGHT_TREND,
            today,
        )

        assertTrue(first.facts.all { it.id.startsWith("weight.") })
        assertTrue(first.fact("weight.trend.sufficient")!!.flagValue!!)
        assertEquals(14.0, first.fact("weight.weigh_ins_14d")!!.numberValue!!, 0.0)
        assertEquals(-0.6, first.fact("weight.change_14d.kg")!!.numberValue!!, 0.0001)
        assertTrue(first.serialize().toString() != second.serialize().toString())
    }

    @Test
    fun `相同输入序列化结果稳定且只包含约定字段`() {
        val input = AiInsightContextInput(
            plan = plan,
            today = AiInsightTodayFacts(
                consumedKcal = 900,
                proteinG = 50.0,
                recordedMeals = setOf(MealType.BREAKFAST, MealType.LUNCH),
            ),
        )
        val first = AiInsightContextBuilder.build(input, AiInsightTask.NEXT_MEAL, today).serialize()
        val second = AiInsightContextBuilder.build(input, AiInsightTask.NEXT_MEAL, today).serialize()
        assertEquals(first, second)
        val success = first as AiInsightPromptResult.Success
        val root = Json.parseToJsonElement(success.json).jsonObject
        assertEquals(setOf("schema", "task", "asOfEpochDay", "facts", "unavailable"), root.keys)
        assertFalse(success.json.contains("privateNotes"))
        assertFalse(success.json.contains("screening"))
        assertFalse(success.json.contains("bodyMarkdown"))
    }

    @Test
    fun `超过事实或字符上限时显式失败不截断`() {
        val tooMany = AiInsightContext(
            task = AiInsightTask.NEXT_STEP,
            asOfEpochDay = end,
            facts = (0 until 41).map { index ->
                AiEvidenceFact(
                    id = "fact.$index",
                    kind = AiEvidenceKind.DECISION,
                    numberValue = index.toDouble(),
                    flagValue = null,
                    codes = emptyList(),
                    observedEpochDay = end,
                )
            },
        )
        val tooLong = AiInsightContext(
            task = AiInsightTask.NEXT_STEP,
            asOfEpochDay = end,
            facts = listOf(
                AiEvidenceFact(
                    id = "fact.long",
                    kind = AiEvidenceKind.DECISION,
                    numberValue = null,
                    flagValue = null,
                    codes = listOf("x".repeat(6000)),
                    observedEpochDay = end,
                ),
            ),
        )

        assertTrue(tooMany.serialize() is AiInsightPromptResult.Failure)
        assertTrue(tooLong.serialize() is AiInsightPromptResult.Failure)
    }

    @Test
    fun `阶段回顾任务只发送回顾规则事实`() {
        val context = AiInsightContextBuilder.build(
            AiInsightContextInput(
                plan = plan,
                today = AiInsightTodayFacts(waterMl = 500, recordedMeals = setOf(MealType.LUNCH)),
                review = advice(RuleCode.PLATEAU_WATCH),
                nutritionAssessment = sufficientAssessment,
            ),
            AiInsightTask.STAGE_REVIEW_SUMMARY,
            today,
        )
        val ids = context.facts.map { it.id }
        assertEquals("PLATEAU_WATCH", context.fact("review.rule_code")!!.codes.single())
        assertFalse("today.water.ml" in ids)
        assertFalse("today.meals" in ids)
    }

    private fun AiInsightContext.fact(id: String): AiEvidenceFact? = facts.firstOrNull { it.id == id }

    private fun advice(code: RuleCode): ReviewAdvice = ReviewAdvice(
        code = code,
        title = code.name,
        detail = code.name,
        evidence = ReviewEvidence(
            effectiveDietDays = 8,
            proteinTargetDays = 3,
            recentWeightReadings = 7,
            priorWeightReadings = 7,
            averageKcal = 1450,
            averageProteinG = 68.0,
            exerciseSessions = 0,
            exerciseMinutes = 0,
            weeklyChangePercent = -0.5,
            requiredProteinTargetDays = 5,
        ),
    )
}
