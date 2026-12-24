package com.joont.loseweight.domain.rules

import com.joont.loseweight.domain.model.Phase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class NutritionAndTrendTest {
    @Test
    fun nutritionIsComputedFromSnapshotPerHundredGrams() {
        val chicken = NutritionCalculator.forEntry(165.0, 31.0, 3.6, 0.0, 150.0)
        assertEquals(248, chicken.kcal)
        assertEquals(46.5, chicken.proteinG, 0.0001)
        assertEquals(5.4, chicken.fatG, 0.0001)
        assertEquals(0.0, chicken.carbsG, 0.0001)
    }

    @Test
    fun portionBoundsAreInclusive() {
        assertTrue(NutritionCalculator.isValidGrams(1.0))
        assertTrue(NutritionCalculator.isValidGrams(2000.0))
        assertFalse(NutritionCalculator.isValidGrams(0.9))
        assertFalse(NutritionCalculator.isValidGrams(2000.1))
        assertFalse(NutritionCalculator.isValidGrams(Double.NaN))
        var threw = false
        try {
            NutritionCalculator.forEntry(100.0, 1.0, 1.0, 1.0, 0.0)
        } catch (_: IllegalArgumentException) {
            threw = true
        }
        assertTrue(threw)
    }

    @Test
    fun sumsAndRatioDoNotOverflowTarget() {
        val entries = listOf(
            com.joont.loseweight.domain.model.NutritionSnapshot(300, 20.1, 8.0, 30.0),
            com.joont.loseweight.domain.model.NutritionSnapshot(520, 31.2, 12.2, 55.5),
        )
        assertEquals(820, NutritionCalculator.sumKcal(entries))
        assertEquals(51.3, NutritionCalculator.sumMacroG(entries.map { it.proteinG }), 0.0001)
        assertEquals(0.5f, NutritionCalculator.macroRatio(50.0, 100.0), 0.0001f)
        assertEquals(1f, NutritionCalculator.macroRatio(150.0, 100.0), 0.0001f)
        assertEquals(0f, NutritionCalculator.macroRatio(20.0, 0.0), 0.0001f)
    }

    @Test
    fun movingAverageSpansInclusiveSevenDayWindow() {
        val date = LocalDate.of(2026, 1, 15)
        val end = date.toEpochDay()
        val readings = listOf(
            WeightReading(end - 7, 99.0),
            WeightReading(end - 6, 60.0),
            WeightReading(end - 3, 60.2),
            WeightReading(end - 1, 60.1),
            WeightReading(end, 60.3),
        )
        val recent = WeightTrendCalculator.recentMean(readings, date)
        assertEquals(4, recent.validReadings)
        assertEquals(60.15, recent.meanKg!!, 0.00001)
        assertFalse(recent.lowConfidence)
        val onlyThree = readings.filter { it.epochDay != end - 6 }
        assertTrue(WeightTrendCalculator.recentMean(onlyThree, date).lowConfidence)
    }

    @Test
    fun movingAverageChartPointsUseOnlyRealWeighingDaysWithEnoughWindowReadings() {
        val end = LocalDate.of(2026, 1, 7).toEpochDay()
        val weights = listOf(65.0, 65.2, 64.8, 65.1, 64.6, 64.9, 64.7)
        val readings = weights.mapIndexed { index, kg -> WeightReading(end - 6 + index, kg) }
        val series = WeightTrendCalculator.movingAverageAtReadings(readings)
        // 第一天窗口里只有一次称重，不用原始值冒充均线；从第二天起才有点。
        assertEquals(readings.drop(1).map { it.epochDay }, series.map { it.epochDay })
        assertEquals(65.1, series.first().weightKg, 1e-9)
        assertEquals(end, series.last().epochDay)
        assertEquals(64.9, series.last().weightKg, 1e-9)

        val sparse = listOf(
            WeightReading(end - 10, 65.0),
            WeightReading(end - 3, 64.0),
            WeightReading(end, 65.0),
        )
        val sparseSeries = WeightTrendCalculator.movingAverageAtReadings(sparse)
        assertEquals(listOf(end), sparseSeries.map { it.epochDay })
        assertEquals(64.5, sparseSeries.single().weightKg, 1e-9)

        assertTrue(WeightTrendCalculator.movingAverageAtReadings(listOf(WeightReading(end, 64.0))).isEmpty())
        assertTrue(WeightTrendCalculator.movingAverageAtReadings(emptyList()).isEmpty())
    }

    @Test
    fun trendComparesRecentSevenDaysWithPriorSevenDays() {
        val date = LocalDate.of(2026, 1, 15)
        val end = date.toEpochDay()
        val readings = (-13L..-7L).map { WeightReading(end + it, 61.0 + ((it + 13) * 0.1)) } +
            (-6L..0L).map { WeightReading(end + it, 60.4) }
        val trend = WeightTrendCalculator.trend(readings, date)
        assertEquals(60.4, trend.recent.meanKg!!, 0.00001)
        assertEquals(61.3, trend.prior.meanKg!!, 0.00001)
        assertEquals(-0.9, trend.weeklyChangeKg!!, 0.00001)
        assertEquals(-0.9 / 61.3 * 100, trend.weeklyChangePercent!!, 0.00001)
        assertFalse(trend.isLowConfidence)
        assertTrue(trend.hasEnoughForAdjustment)
    }

    @Test
    fun noWeightDataMeansNoTrendConclusion() {
        val trend = WeightTrendCalculator.trend(emptyList(), LocalDate.of(2026, 1, 15))
        assertNull(trend.recent.meanKg)
        assertNull(trend.weeklyChangeKg)
        assertTrue(trend.isLowConfidence)
        assertFalse(trend.hasEnoughForAdjustment)
    }

    @Test
    fun bmiAndAnomalyConfirmation() {
        assertEquals(22.77, WeightTrendCalculator.bmi(62.0, 165.0)!!, 0.01)
        assertTrue(WeightTrendCalculator.isUnderweight(18.4))
        assertFalse(WeightTrendCalculator.isUnderweight(18.5))
        assertNull(WeightTrendCalculator.bmi(0.0, 165.0))
        assertFalse(WeightTrendCalculator.needsAnomalyConfirmation(60.0, 60.5, isFirst = false))
        assertTrue(WeightTrendCalculator.needsAnomalyConfirmation(64.0, 60.5, isFirst = false))
        assertFalse(WeightTrendCalculator.needsAnomalyConfirmation(64.0, null, isFirst = true))
    }

    @Test
    fun goalProgressUsesStartCurrentAndGoal() {
        val progress = WeightTrendCalculator.goalProgress(startKg = 62.0, currentKg = 60.4, goalKg = 59.0)!!
        assertEquals(1.6, progress.lostKg, 0.00001)
        assertEquals(1.4, progress.remainingKg, 0.00001)
        assertEquals(0.5333f, progress.fraction, 0.0001f)
        assertFalse(progress.isReached)
    }

    @Test
    fun goalProgressClampsAndHandlesReachedGainedAndInvalid() {
        val reached = WeightTrendCalculator.goalProgress(62.0, 58.9, 59.0)!!
        assertEquals(1f, reached.fraction)
        assertTrue(reached.isReached)
        assertTrue(reached.remainingKg < 0)

        val gained = WeightTrendCalculator.goalProgress(62.0, 62.5, 59.0)!!
        assertEquals(0f, gained.fraction)
        assertFalse(gained.isReached)
        assertTrue(gained.lostKg < 0)

        val sameStartAndGoal = WeightTrendCalculator.goalProgress(59.0, 59.2, 59.0)!!
        assertEquals(0f, sameStartAndGoal.fraction)
        assertFalse(sameStartAndGoal.isReached)

        val gainingGoal = WeightTrendCalculator.goalProgress(59.0, 60.4, 62.0)!!
        assertEquals(0.4667f, gainingGoal.fraction, 0.0001f)
        assertFalse(gainingGoal.isReached)

        assertNull(WeightTrendCalculator.goalProgress(Double.NaN, 60.4, 59.0))
        assertNull(WeightTrendCalculator.goalProgress(62.0, 0.0, 59.0))
    }

    @Test
    fun twelveWeekPlanPhasesUseElapsedDaysFromStart() {
        val start = LocalDate.of(2026, 1, 1).toEpochDay()
        assertEquals(1, PlanPhaseCalculator.weekFor(start, start))
        assertEquals(1, PlanPhaseCalculator.weekFor(start, start + 6))
        assertEquals(2, PlanPhaseCalculator.weekFor(start, start + 7))
        assertEquals(Phase.ADAPT, PlanPhaseCalculator.phaseForWeek(2))
        assertEquals(Phase.STEADY, PlanPhaseCalculator.phaseForWeek(3))
        assertEquals(Phase.CONSOLIDATE, PlanPhaseCalculator.phaseForWeek(12))
        assertNull(PlanPhaseCalculator.phaseForWeek(13))
        assertFalse(PlanPhaseCalculator.isFinished(start, start + 83))
        assertTrue(PlanPhaseCalculator.isFinished(start, start + 84))
    }
}
