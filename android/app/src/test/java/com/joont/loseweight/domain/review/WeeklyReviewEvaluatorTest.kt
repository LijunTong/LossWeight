package com.joont.loseweight.domain.review

import com.joont.loseweight.domain.model.MealType
import com.joont.loseweight.domain.rules.WeightReading
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WeeklyReviewEvaluatorTest {
    private val date = LocalDate.of(2026, 2, 14)
    private val end = date.toEpochDay()
    private val start = date.minusDays(14)

    private fun mealLogs(days: Int = 14, proteinLow: Boolean = false): List<ReviewMealLog> {
        val result = mutableListOf<ReviewMealLog>()
        for (offset in 0 until days) {
            val day = end - offset
            val proteinScale = if (proteinLow) 0.5 else 1.0
            result += ReviewMealLog(day, MealType.BREAKFAST, 350, 20.0 * proteinScale)
            result += ReviewMealLog(day, MealType.LUNCH, 650, 35.0 * proteinScale)
            result += ReviewMealLog(day, MealType.DINNER, 550, 25.0 * proteinScale)
        }
        return result
    }

    private fun weights(recent: Double = 60.4, prior: Double = 61.0): List<WeightReading> =
        (-13L..-7L).map { WeightReading(end + it, prior) } + (-6L..0L).map { WeightReading(end + it, recent) }

    private fun input(
        target: Int = 1540,
        floor: Int = 1200,
        meals: List<ReviewMealLog> = mealLogs(),
        weightReadings: List<WeightReading> = weights(),
        exercises: List<ReviewExerciseLog> = emptyList(),
        previousTooFast: Boolean = false,
        plateauWatchActive: Boolean = false,
        bmiUnderweight: Boolean = false,
        planStart: LocalDate = start,
    ) = ReviewInput(
        evaluationDate = date,
        planStartDate = planStart,
        currentTargetKcal = target,
        currentProteinTargetG = 83,
        floorKcal = floor,
        mealLogs = meals,
        weightReadings = weightReadings,
        exerciseLogs = exercises,
        previousTooFast = previousTooFast,
        plateauWatchActive = plateauWatchActive,
        bmiUnderweight = bmiUnderweight,
    )

    @Test
    fun beforeFourteenDaysNoJudgementIsMade() {
        val advice = WeeklyReviewEvaluator.evaluate(input(planStart = date.minusDays(12)))
        assertEquals(RuleCode.TOO_EARLY, advice.code)
        assertNull(advice.proposal)
        assertEquals(RuleCode.TOO_EARLY, WeeklyReviewEvaluator.evaluate(input(planStart = date.minusDays(13))).code)
    }

    @Test
    fun fourteenCompletedPlanDaysAreTheEvaluationBoundary() {
        val advice = WeeklyReviewEvaluator.evaluate(input(planStart = date.minusDays(14)))
        assertTrue(advice.code != RuleCode.TOO_EARLY)
        assertEquals(start, date.minusDays(14))
        assertTrue(!WeeklyReviewEvaluator.shouldOfferNextReview(start, date.minusDays(1), null))
        assertTrue(WeeklyReviewEvaluator.shouldOfferNextReview(start, date, null))
    }

    @Test
    fun sparseLoggingReturnsInsufficientDataWithoutAdjustment() {
        val sparseMeals = mealLogs(days = 4)
        val advice = WeeklyReviewEvaluator.evaluate(input(meals = sparseMeals, weightReadings = weights()))
        assertEquals(RuleCode.INSUFFICIENT_DATA, advice.code)
        assertNull(advice.proposal)
        assertTrue(advice.evidence.effectiveDietDays < 7)
    }

    @Test
    fun sparseWeightsAlsoCountAsInsufficientData() {
        val fewWeights = listOf(WeightReading(end - 6, 60.0), WeightReading(end - 5, 60.1), WeightReading(end, 60.2), WeightReading(end - 8, 61.0))
        val advice = WeeklyReviewEvaluator.evaluate(input(weightReadings = fewWeights))
        assertEquals(RuleCode.INSUFFICIENT_DATA, advice.code)
        assertNull(advice.proposal)
    }

    @Test
    fun appropriatePaceNeedsNoChange() {
        val advice = WeeklyReviewEvaluator.evaluate(input())
        assertEquals(RuleCode.ON_TRACK, advice.code)
        assertNull(advice.proposal)
        assertEquals(14, advice.evidence.effectiveDietDays)
        assertEquals(14, advice.evidence.proteinTargetDays)
        assertEquals(9, advice.evidence.requiredProteinTargetDays)
        assertEquals(7, advice.evidence.recentWeightReadings)
        assertEquals(7, advice.evidence.priorWeightReadings)
        assertEquals(60.4, advice.evidence.recentAverageWeightKg!!, 0.0001)
        assertEquals(61.0, advice.evidence.priorAverageWeightKg!!, 0.0001)
        assertEquals(-0.6, advice.evidence.weeklyChangeKg!!, 0.0001)
    }

    @Test
    fun oneFastWeekOnlyTriggersObservation() {
        val advice = WeeklyReviewEvaluator.evaluate(input(weightReadings = weights(recent = 60.2)))
        assertEquals(RuleCode.TOO_FAST, advice.code)
        assertNull(advice.proposal)
        assertTrue(advice.detail.contains("下一次"))
    }

    @Test
    fun twoConsecutiveFastWeeksRaiseTargetByOneHundred() {
        val advice = WeeklyReviewEvaluator.evaluate(input(weightReadings = weights(recent = 60.2), previousTooFast = true))
        assertEquals(RuleCode.TOO_FAST, advice.code)
        val proposal = advice.proposal!!
        assertEquals(1640, proposal.newTargetKcal)
        assertEquals(100, proposal.deltaKcal)
        assertNull(proposal.alternativeActivity)
    }

    @Test
    fun firstPlateauWeekOnlyObservesEvenWhenProteinIsGood() {
        val advice = WeeklyReviewEvaluator.evaluate(input(weightReadings = weights(recent = 60.97)))
        assertEquals(RuleCode.PLATEAU_WATCH, advice.code)
        assertNull(advice.proposal)
    }

    @Test
    fun confirmedPlateauWithLowProteinSuggestsProteinFirstNotCutting() {
        val advice = WeeklyReviewEvaluator.evaluate(
            input(
                meals = mealLogs(proteinLow = true),
                weightReadings = weights(recent = 60.97),
                plateauWatchActive = true,
            ),
        )
        assertEquals(RuleCode.PROTEIN_FIRST, advice.code)
        assertNull(advice.proposal)
        assertEquals(0, advice.evidence.proteinTargetDays)
    }

    @Test
    fun confirmedPlateauWithGoodProteinLowersTargetByOneHundred() {
        val advice = WeeklyReviewEvaluator.evaluate(
            input(weightReadings = weights(recent = 60.97), plateauWatchActive = true),
        )
        assertEquals(RuleCode.PLATEAU_CONFIRMED, advice.code)
        val proposal = advice.proposal!!
        assertEquals(1440, proposal.newTargetKcal)
        assertEquals(-100, proposal.deltaKcal)
        assertNull(proposal.alternativeActivity)
    }

    @Test
    fun plateauProteinTargetRequiresSixtyPercentOfEffectiveDays() {
        fun mixed(proteinGoodDays: Int): List<ReviewMealLog> {
            val good = mealLogs(days = 14)
            return good.mapIndexed { index, log ->
                if (index / 3 < proteinGoodDays) log else log.copy(proteinG = log.proteinG * 0.5)
            }
        }
        val nineDays = WeeklyReviewEvaluator.evaluate(
            input(meals = mixed(9), weightReadings = weights(recent = 60.97), plateauWatchActive = true),
        )
        assertEquals(14, nineDays.evidence.effectiveDietDays)
        assertEquals(9, nineDays.evidence.proteinTargetDays)
        assertEquals(RuleCode.PLATEAU_CONFIRMED, nineDays.code)
        val eightDays = WeeklyReviewEvaluator.evaluate(
            input(meals = mixed(8), weightReadings = weights(recent = 60.97), plateauWatchActive = true),
        )
        assertEquals(8, eightDays.evidence.proteinTargetDays)
        assertEquals(RuleCode.PROTEIN_FIRST, eightDays.code)
        assertNull(eightDays.proposal)
    }

    @Test
    fun proteinOnNonEffectiveDaysDoesNotCount() {
        val fullDaysOnlySix = mealLogs(days = 6) + (6 until 14).map { offset ->
            ReviewMealLog(end - offset, MealType.SNACK, 250, 35.0)
        }
        val summary = WeeklyReviewEvaluator.behaviorSummary(input(meals = fullDaysOnlySix))
        assertEquals(6, summary.effectiveDietDays)
        assertEquals(6, summary.proteinTargetDays)
        val advice = WeeklyReviewEvaluator.evaluate(
            input(meals = fullDaysOnlySix, weightReadings = weights(recent = 60.97)),
        )
        assertEquals(RuleCode.INSUFFICIENT_DATA, advice.code)
    }

    @Test
    fun atFloorNeverLowersTargetAndOffersActivityAlternative() {
        val advice = WeeklyReviewEvaluator.evaluate(
            input(target = 1200, floor = 1200, weightReadings = weights(recent = 60.97), plateauWatchActive = true),
        )
        assertEquals(RuleCode.INCREASE_ACTIVITY, advice.code)
        val proposal = advice.proposal!!
        assertEquals(1200, proposal.newTargetKcal)
        assertEquals(0, proposal.deltaKcal)
        assertNotNull(proposal.alternativeActivity)
        assertTrue(advice.evidence.exerciseMinutes < WeeklyReviewEvaluator.ACTIVITY_ALTERNATIVE_MINUTES)
    }

    @Test
    fun atFloorWithHighActivityNeedsProfessionalInsteadOfMoreRestriction() {
        val exercises = (0 until 5).map { ReviewExerciseLog(end - it, 30) }
        val advice = WeeklyReviewEvaluator.evaluate(
            input(target = 1200, floor = 1200, weightReadings = weights(recent = 60.97), plateauWatchActive = true, exercises = exercises),
        )
        assertEquals(RuleCode.NEEDS_PROFESSIONAL, advice.code)
        assertNull(advice.proposal)
        assertEquals(150, advice.evidence.exerciseMinutes)
    }

    @Test
    fun behaviorSummaryUsesOnlyRecentWeekAndReportsEngagement() {
        val exercises = listOf(ReviewExerciseLog(end, 30), ReviewExerciseLog(end - 1, 25))
        val summary = WeeklyReviewEvaluator.behaviorSummary(input(meals = mealLogs(days = 5), exercises = exercises))
        assertEquals(end - 6, summary.windowStartEpochDay)
        assertEquals(end, summary.windowEndEpochDay)
        assertEquals(5, summary.effectiveDietDays)
        assertEquals(7, summary.trackedDays)
        assertEquals(5, summary.proteinTargetDays)
        assertEquals(-0.6, summary.weightChangeKg!!, 0.0001)
        assertEquals(2, summary.exerciseSessions)
        assertEquals(55, summary.exerciseMinutes)
        assertEquals(60.4, summary.averageWeightKg!!, 0.0001)
        assertEquals(1550, summary.averageKcal)
    }

    @Test
    fun acceptingAdjustmentCreatesTomorrowsNewTargetAndMacros() {
        val advice = WeeklyReviewEvaluator.evaluate(input(weightReadings = weights(recent = 60.97), plateauWatchActive = true))
        val decision = PlanAdjustmentPolicy.accept(advice, date, previousPlanTargetKcal = 1540, floorKcal = 1200, goalWeightKg = 56.0)
        assertTrue(decision is PlanAdjustmentPolicy.Decision.Accepted)
        decision as PlanAdjustmentPolicy.Decision.Accepted
        assertEquals(end + 1, decision.effectiveFromEpochDay)
        assertEquals(1440, decision.newTargetKcal)
        assertEquals(78, decision.newProteinG)
        assertEquals(40, decision.newFatG)
        assertEquals(192, decision.newCarbsG)
        assertEquals(RuleCode.PLATEAU_CONFIRMED, decision.reasonCode)
    }

    @Test
    fun observationAdviceCannotBeAcceptedAsAdjustment() {
        val advice = WeeklyReviewEvaluator.evaluate(input(weightReadings = weights(recent = 60.97)))
        val decision = PlanAdjustmentPolicy.accept(advice, date, previousPlanTargetKcal = 1540, floorKcal = 1200, goalWeightKg = 56.0)
        assertTrue(decision is PlanAdjustmentPolicy.Decision.Rejected)
    }

    @Test
    fun nextReviewCadenceIsAtLeastFourteenDaysAfterLastReview() {
        assertTrue(WeeklyReviewEvaluator.shouldOfferNextReview(start, date, null))
        assertTrue(!WeeklyReviewEvaluator.shouldOfferNextReview(start, date.plusDays(1), date))
        assertTrue(WeeklyReviewEvaluator.shouldOfferNextReview(start, date.plusDays(14), date))
    }

    @Test
    fun underweightPausesEvenWhenAPlateauProposalWouldOtherwiseExist() {
        val advice = WeeklyReviewEvaluator.evaluate(
            input(weightReadings = weights(recent = 60.97), plateauWatchActive = true, bmiUnderweight = true),
        )
        assertEquals(RuleCode.UNDERWEIGHT, advice.code)
        assertNull(advice.proposal)
        assertEquals(14, advice.evidence.effectiveDietDays)
    }

    @Test
    fun policyRejectsProposalWhenBmiIsUnderweight() {
        val advice = WeeklyReviewEvaluator.evaluate(input(weightReadings = weights(recent = 60.97), plateauWatchActive = true))
        assertNotNull(advice.proposal)
        val decision = PlanAdjustmentPolicy.accept(
            advice, date, previousPlanTargetKcal = 1540, floorKcal = 1200, goalWeightKg = 56.0, bmiUnderweight = true,
        )
        assertTrue(decision is PlanAdjustmentPolicy.Decision.Rejected)
        assertTrue((decision as PlanAdjustmentPolicy.Decision.Rejected).reason.contains("18.5"))
    }

    @Test
    fun insufficientDataReviewCanRetryAfterThreeDaysWhileOthersWaitFourteenDays() {
        assertEquals(3L, WeeklyReviewEvaluator.reviewCooldownDays(RuleCode.INSUFFICIENT_DATA))
        assertEquals(date.plusDays(3), WeeklyReviewEvaluator.nextReviewEligibleOn(date, RuleCode.INSUFFICIENT_DATA))
        assertEquals(14L, WeeklyReviewEvaluator.reviewCooldownDays(RuleCode.ON_TRACK))
        assertEquals(14L, WeeklyReviewEvaluator.reviewCooldownDays(RuleCode.PLATEAU_CONFIRMED))
        assertEquals(date.plusDays(14), WeeklyReviewEvaluator.nextReviewEligibleOn(date, RuleCode.TOO_FAST))
    }
}
