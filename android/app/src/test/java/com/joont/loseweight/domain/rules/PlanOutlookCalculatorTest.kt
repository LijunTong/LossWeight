package com.joont.loseweight.domain.rules

import com.joont.loseweight.domain.model.DailyTargets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanOutlookCalculatorTest {
    @Test
    fun twelveWeekProjectionUsesTheSameModerateDeficitWithoutHidingTheGoalGap() {
        val outlook = PlanOutlookCalculator.forDeficit(65.0, 59.0, 302.5)!!

        assertEquals(0.275, outlook.predictedWeeklyKg, 0.00001)
        assertEquals(3.3, outlook.predicted12WeekLossKg, 0.00001)
        assertEquals(61.7, outlook.estimatedWeightAfter12WeeksKg, 0.00001)
        assertEquals(2.7, outlook.remainingAfter12WeeksKg, 0.00001)
        assertFalse(outlook.reachesGoalWithin12Weeks)
    }

    @Test
    fun goalWithinProjectionIsMarkedReachedWithoutNegativeRemaining() {
        val outlook = PlanOutlookCalculator.forDeficit(65.0, 63.5, 330.0)!!

        assertEquals(61.4, outlook.estimatedWeightAfter12WeeksKg, 0.00001)
        assertEquals(0.0, outlook.remainingAfter12WeeksKg, 0.0)
        assertTrue(outlook.reachesGoalWithin12Weeks)
    }

    @Test
    fun exactGoalAtTwelveWeeksIsReached() {
        val outlook = PlanOutlookCalculator.forDeficit(65.0, 61.7, 302.5)!!

        assertEquals(61.7, outlook.estimatedWeightAfter12WeeksKg, 0.00001)
        assertTrue(outlook.reachesGoalWithin12Weeks)
        assertEquals(0.0, outlook.remainingAfter12WeeksKg, 0.0)
    }

    @Test
    fun targetsProjectionMatchesTheEvaluatorPredictionFields() {
        val targets = DailyTargets(
            kcal = 1310, proteinG = 83, fatG = 36, carbsG = 163,
            bmrKcal = 1341.0, tdeeKcal = 1612.5, deficitKcal = 302.5,
            predictedWeeklyKg = 302.5 * 7 / 7700, predicted12WeekKg = 302.5 * 84 / 7700,
            formulaVersion = EnergyPlanCalculator.FORMULA_VERSION,
        )
        val outlook = PlanOutlookCalculator.forTargets(65.0, 59.0, targets)!!

        assertEquals(65.0 - targets.predicted12WeekKg, outlook.estimatedWeightAfter12WeeksKg, 0.00001)
        assertEquals(targets.predicted12WeekKg, outlook.predicted12WeekLossKg, 0.00001)
        assertFalse(outlook.reachesGoalWithin12Weeks)
    }

    @Test
    fun invalidBodyOrDeficitDoesNotProduceAConfidentPrediction() {
        assertNull(PlanOutlookCalculator.forDeficit(65.0, 59.0, -1.0))
        assertNull(PlanOutlookCalculator.forDeficit(65.0, 65.0, 300.0))
        assertNull(PlanOutlookCalculator.forDeficit(65.0, 66.0, 300.0))
        assertNull(PlanOutlookCalculator.forDeficit(Double.NaN, 59.0, 300.0))
        assertNull(PlanOutlookCalculator.forDeficit(0.0, 59.0, 300.0))
        assertNull(PlanOutlookCalculator.forDeficit(65.0, 59.0, Double.POSITIVE_INFINITY))
    }
}
