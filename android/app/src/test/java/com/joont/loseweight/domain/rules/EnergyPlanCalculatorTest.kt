package com.joont.loseweight.domain.rules

import com.joont.loseweight.domain.model.ActivityLevel
import com.joont.loseweight.domain.model.EnergySex
import com.joont.loseweight.domain.model.PlanInput
import com.joont.loseweight.domain.model.PlanOutcome
import com.joont.loseweight.domain.model.PlanRejectReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EnergyPlanCalculatorTest {
    private fun eligible(input: PlanInput) =
        (EnergyPlanCalculator.evaluate(input, screeningPassed = true) as PlanOutcome.Eligible).targets
    private fun rejected(input: PlanInput) =
        EnergyPlanCalculator.evaluate(input, screeningPassed = true) as PlanOutcome.Rejected

    @Test
    fun baselineFemaleMatchesAcceptanceVector() {
        val targets = eligible(PlanInput(30, 165.0, 62.0, 59.0, EnergySex.FEMALE, ActivityLevel.LIGHT))
        assertEquals(1540, targets.kcal)
        assertEquals(83, targets.proteinG)
        assertEquals(43, targets.fatG)
        assertEquals(205, targets.carbsG)
        assertEquals(1340.25, targets.bmrKcal, 0.0001)
        assertEquals(1842.84375, targets.tdeeKcal, 0.0001)
        assertEquals(302.84375, targets.deficitKcal, 0.0001)
        assertEquals(302.84375 * 7 / 7700, targets.predictedWeeklyKg, 0.00001)
        assertEquals(302.84375 * 84 / 7700, targets.predicted12WeekKg, 0.00001)
        assertEquals("energy-v1", targets.formulaVersion)
    }

    @Test
    fun unsafeGoalIsRejectedBeforeEnergyBudgetForMale() {
        assertEquals(
            PlanRejectReason.GOAL_UNSAFE,
            rejected(PlanInput(30, 175.0, 80.0, 70.0, EnergySex.MALE, ActivityLevel.MODERATE)).reason,
        )
    }

    @Test
    fun unspecifiedSexUsesLowerEquationAndFlagsConservativeEstimate() {
        val targets = eligible(PlanInput(30, 165.0, 62.0, 56.0, EnergySex.UNSPECIFIED, ActivityLevel.LIGHT))
        assertEquals(1340.25, targets.bmrKcal, 0.0001)
        assertEquals(1540, targets.kcal)
        assertTrue(targets.isConservativeEstimate)
    }

    @Test
    fun screeningMustPassBeforeAnyEstimate() {
        val defaultOutcome = EnergyPlanCalculator.evaluate(
            PlanInput(30, 165.0, 62.0, 56.0, EnergySex.FEMALE, ActivityLevel.LIGHT),
        )
        assertEquals(PlanRejectReason.SCREENING_REQUIRED, (defaultOutcome as PlanOutcome.Rejected).reason)
        val outcome = EnergyPlanCalculator.evaluate(
            PlanInput(30, 165.0, 62.0, 56.0, EnergySex.FEMALE, ActivityLevel.LIGHT),
            screeningPassed = false,
        )
        assertEquals(PlanRejectReason.SCREENING_REQUIRED, (outcome as PlanOutcome.Rejected).reason)
    }

    @Test
    fun ageOutsideEighteenToSixtyFourIsRejected() {
        assertEquals(PlanRejectReason.AGE_OUT_OF_RANGE, rejected(PlanInput(17, 165.0, 62.0, 56.0, EnergySex.FEMALE, ActivityLevel.LIGHT)).reason)
        assertEquals(PlanRejectReason.AGE_OUT_OF_RANGE, rejected(PlanInput(65, 165.0, 62.0, 56.0, EnergySex.FEMALE, ActivityLevel.LIGHT)).reason)
        assertTrue(EnergyPlanCalculator.evaluate(PlanInput(18, 165.0, 62.0, 56.0, EnergySex.FEMALE, ActivityLevel.LIGHT), screeningPassed = true) is PlanOutcome.Eligible)
        assertTrue(EnergyPlanCalculator.evaluate(PlanInput(64, 165.0, 62.0, 56.0, EnergySex.FEMALE, ActivityLevel.LIGHT), screeningPassed = true) is PlanOutcome.Eligible)
    }

    @Test
    fun invalidBodyMetricsAreRejected() {
        assertEquals(PlanRejectReason.INVALID_BODY_METRICS, rejected(PlanInput(30, 90.0, 62.0, 56.0, EnergySex.FEMALE, ActivityLevel.LIGHT)).reason)
        assertEquals(PlanRejectReason.INVALID_BODY_METRICS, rejected(PlanInput(30, 165.0, Double.NaN, 56.0, EnergySex.FEMALE, ActivityLevel.LIGHT)).reason)
    }

    @Test
    fun unsafeOrNonLossGoalIsRejected() {
        assertEquals(PlanRejectReason.GOAL_UNSAFE, rejected(PlanInput(30, 165.0, 62.0, 55.9, EnergySex.FEMALE, ActivityLevel.LIGHT)).reason)
        assertEquals(PlanRejectReason.GOAL_UNSAFE, rejected(PlanInput(30, 165.0, 62.0, 62.0, EnergySex.FEMALE, ActivityLevel.LIGHT)).reason)
        assertEquals(PlanRejectReason.GOAL_UNSAFE, rejected(PlanInput(30, 165.0, 62.0, 45.0, EnergySex.FEMALE, ActivityLevel.LIGHT)).reason)
        assertTrue(EnergyPlanCalculator.evaluate(PlanInput(30, 165.0, 62.0, 56.0, EnergySex.FEMALE, ActivityLevel.LIGHT), screeningPassed = true) is PlanOutcome.Eligible)
    }

    @Test
    fun underweightRejectsAnyWeightLossPlanBeforeBudget() {
        assertEquals(
            PlanRejectReason.UNDERWEIGHT,
            rejected(PlanInput(30, 165.0, 50.0, 45.0, EnergySex.FEMALE, ActivityLevel.LIGHT)).reason,
        )
        assertEquals(
            PlanRejectReason.UNDERWEIGHT,
            rejected(PlanInput(30, 175.0, 55.0, 52.0, EnergySex.MALE, ActivityLevel.MODERATE)).reason,
        )
    }

    @Test
    fun bmiAtOrAboveEighteenPointFiveIsNotBlockedAsUnderweight() {
        val outcome = EnergyPlanCalculator.evaluate(
            PlanInput(30, 165.0, 50.4, 50.38, EnergySex.FEMALE, ActivityLevel.LIGHT),
            screeningPassed = true,
        )
        assertTrue((outcome as? PlanOutcome.Rejected)?.reason != PlanRejectReason.UNDERWEIGHT)
    }

    @Test
    fun femaleBudgetNeverDropsBelowTwelveHundred() {
        val targets = eligible(PlanInput(35, 160.0, 52.0, 48.0, EnergySex.FEMALE, ActivityLevel.SEDENTARY))
        assertEquals(1200, targets.kcal)
        assertTrue(targets.kcal >= 1200)
        assertEquals(67, targets.proteinG)
        assertEquals(33, targets.fatG)
        assertEquals(159, targets.carbsG)
        assertEquals(targets.tdeeKcal - 1200, targets.deficitKcal, 0.0001)
    }

    @Test
    fun tooSmallDeficitAtFloorIsRejected() {
        assertEquals(
            PlanRejectReason.INSUFFICIENT_DEFICIT,
            rejected(PlanInput(50, 155.0, 48.0, 46.0, EnergySex.FEMALE, ActivityLevel.SEDENTARY)).reason,
        )
    }

    @Test
    fun maleFloorIsFifteenHundred() {
        val targets = eligible(PlanInput(45, 165.0, 58.0, 54.0, EnergySex.MALE, ActivityLevel.SEDENTARY))
        assertTrue(targets.kcal >= 1500)
    }

    @Test
    fun roundingToTenUsesHalfUp() {
        assertEquals(1540, EnergyPlanCalculator.roundTo10(1544.9))
        assertEquals(1540, EnergyPlanCalculator.roundTo10(1545.0))
        assertEquals(1550, EnergyPlanCalculator.roundTo10(1546.0))
    }

    @Test
    fun macroRoundingExampleIsStable() {
        val macros = MacroCalculator.forTarget(1540, 59.0)!!
        assertEquals(83, macros.proteinG)
        assertEquals(43, macros.fatG)
        assertEquals(205, macros.carbsG)
    }
}
