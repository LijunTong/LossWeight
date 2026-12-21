package com.joont.loseweight.domain.ai

import com.joont.loseweight.domain.review.NutritionAssessment
import com.joont.loseweight.domain.review.ReviewAdvice
import com.joont.loseweight.domain.review.ReviewEvidence
import com.joont.loseweight.domain.review.RuleCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NextStepDecisionEngineTest {
    private val assessment = NutritionAssessment(
        effectiveDietDays = 8,
        dataSufficient = true,
        averageKcal = 1450.0,
        averageProteinG = 68.0,
        averageFatG = 41.0,
        averageCarbsG = 190.0,
        calorieDeltaKcal = -60.0,
        proteinDeltaG = -15.0,
        fatDeltaG = -2.0,
        carbsDeltaG = -15.0,
        proteinTargetDays = 3,
        requiredProteinTargetDays = 5,
    )

    private val noExercise = NextStepExerciseFacts(recordedMinutes14 = null, hasEnoughData = false)

    @Test
    fun `安全拦截优先级最高`() {
        val result = NextStepDecisionEngine.decide(
            assessment = assessment,
            reviewAdvice = advice(RuleCode.ON_TRACK),
            safetyBlocked = true,
            exerciseFacts = noExercise,
        )
        assertEquals(NextStepFocus.SAFETY, result.focus)
        assertEquals("SAFETY_BLOCKED", result.reasonCode)
        assertEquals(RuleCode.ON_TRACK, result.reviewRuleCode)
    }

    @Test
    fun `有效数据不足时先补一项记录`() {
        val insufficient = assessment.copy(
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
        val result = NextStepDecisionEngine.decide(
            assessment = insufficient,
            reviewAdvice = advice(RuleCode.ON_TRACK),
            safetyBlocked = false,
            exerciseFacts = noExercise,
        )
        assertEquals(NextStepFocus.TRACKING, result.focus)
        assertEquals("INSUFFICIENT_DIET_DATA", result.reasonCode)
    }

    @Test
    fun `阶段回顾已有提案时只交给用户确认`() {
        val result = NextStepDecisionEngine.decide(
            assessment = assessment,
            reviewAdvice = advice(RuleCode.PLATEAU_CONFIRMED, hasProposal = true),
            safetyBlocked = false,
            exerciseFacts = noExercise,
        )
        assertEquals(NextStepFocus.PLAN_REVIEW, result.focus)
        assertEquals("PLATEAU_CONFIRMED", result.reasonCode)
        assertTrue(result.planProposalExists)
    }

    @Test
    fun `已确认蛋白质优先优先于活动替代`() {
        val result = NextStepDecisionEngine.decide(
            assessment = assessment,
            reviewAdvice = advice(RuleCode.PROTEIN_FIRST),
            safetyBlocked = false,
            exerciseFacts = noExercise,
        )
        assertEquals(NextStepFocus.PROTEIN_FIRST, result.focus)
        assertFalse(result.planProposalExists)
    }

    @Test
    fun `现有规则要求活动时不增加运动消耗到预算`() {
        val result = NextStepDecisionEngine.decide(
            assessment = assessment,
            reviewAdvice = advice(RuleCode.INCREASE_ACTIVITY, hasProposal = true),
            safetyBlocked = false,
            exerciseFacts = NextStepExerciseFacts(recordedMinutes14 = 20, hasEnoughData = true),
        )
        assertEquals(NextStepFocus.ACTIVITY, result.focus)
        assertEquals(1450.0, result.assessment.averageKcal!!, 0.0)
        assertEquals(-60.0, result.assessment.calorieDeltaKcal!!, 0.0)
    }

    @Test
    fun `节奏正常时保持当前做法且不修改目标`() {
        val result = NextStepDecisionEngine.decide(
            assessment = assessment,
            reviewAdvice = advice(RuleCode.ON_TRACK),
            safetyBlocked = false,
            exerciseFacts = noExercise,
        )
        assertEquals(NextStepFocus.KEEP_RHYTHM, result.focus)
        assertEquals("ON_TRACK", result.reasonCode)
    }

    @Test
    fun `阶段回顾到期但尚未打开时仍先提示回顾`() {
        val result = NextStepDecisionEngine.decide(
            assessment = assessment,
            reviewAdvice = null,
            safetyBlocked = false,
            exerciseFacts = noExercise,
            reviewDue = true,
        )
        assertEquals(NextStepFocus.PLAN_REVIEW, result.focus)
        assertEquals("REVIEW_DUE", result.reasonCode)
    }

    private fun advice(code: RuleCode, hasProposal: Boolean = false): ReviewAdvice = ReviewAdvice(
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
        proposal = if (hasProposal) {
            com.joont.loseweight.domain.review.AdjustmentProposal(
                newTargetKcal = if (code == RuleCode.INCREASE_ACTIVITY) 1500 else 1400,
                deltaKcal = if (code == RuleCode.TOO_FAST) 100 else if (code == RuleCode.INCREASE_ACTIVITY) 0 else -100,
                alternativeActivity = if (code == RuleCode.INCREASE_ACTIVITY) "activity" else null,
                explanation = "test",
            )
        } else {
            null
        },
    )
}
