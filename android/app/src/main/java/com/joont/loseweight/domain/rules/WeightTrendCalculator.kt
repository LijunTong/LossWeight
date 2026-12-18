package com.joont.loseweight.domain.rules

import com.joont.loseweight.domain.model.Phase
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class WeightReading(val epochDay: Long, val weightKg: Double)

data class WeightWindowStats(
    val meanKg: Double?,
    val validReadings: Int,
    val lowConfidence: Boolean,
)

data class WeightTrend(
    val recent: WeightWindowStats,
    val prior: WeightWindowStats,
    val weeklyChangeKg: Double?,
    val weeklyChangePercent: Double?,
    val isLowConfidence: Boolean,
    val hasEnoughForAdjustment: Boolean,
)

object WeightTrendCalculator {
    const val WINDOW_DAYS = 7L
    const val MIN_READINGS_FOR_DISPLAY = 4
    const val MIN_READINGS_FOR_ADJUSTMENT = 3
    const val BMI_UNDERWEIGHT = 18.5

    fun meanForWindow(readings: List<WeightReading>, endEpochDay: Long, days: Long = WINDOW_DAYS): WeightWindowStats {
        require(days > 0) { "窗口天数必须为正" }
        val start = endEpochDay - days + 1
        val valid = readings.filter { it.epochDay in start..endEpochDay && it.weightKg.isFinite() && it.weightKg > 0 }
        val mean = valid.takeIf { it.isNotEmpty() }?.map { it.weightKg }?.average()
        val count = valid.size
        return WeightWindowStats(mean, count, lowConfidence = count < MIN_READINGS_FOR_DISPLAY)
    }

    fun recentMean(readings: List<WeightReading>, date: LocalDate): WeightWindowStats =
        meanForWindow(readings, date.toEpochDay())

    fun trend(readings: List<WeightReading>, date: LocalDate): WeightTrend {
        val recent = recentMean(readings, date)
        val prior = meanForWindow(readings, date.toEpochDay() - WINDOW_DAYS)
        val hasBoth = recent.meanKg != null && prior.meanKg != null
        val change = if (hasBoth) recent.meanKg!! - prior.meanKg!! else null
        val percent = if (hasBoth && prior.meanKg!! > 0.0) change!! / prior.meanKg * 100.0 else null
        val enough = recent.validReadings >= MIN_READINGS_FOR_ADJUSTMENT &&
            prior.validReadings >= MIN_READINGS_FOR_ADJUSTMENT
        return WeightTrend(
            recent = recent,
            prior = prior,
            weeklyChangeKg = change,
            weeklyChangePercent = percent,
            isLowConfidence = recent.lowConfidence || prior.lowConfidence,
            hasEnoughForAdjustment = enough,
        )
    }

    fun movingAverageSeries(readings: List<WeightReading>, endDate: LocalDate, days: Int): List<Pair<LocalDate, Double?>> {
        require(days >= 0) { "展示天数不能为负" }
        return (0..days).map { offset ->
            val date = endDate.minusDays(offset.toLong())
            date to recentMean(readings, date).meanKg
        }.sortedBy { it.first }
    }

    fun bmi(weightKg: Double, heightCm: Double): Double? {
        if (!weightKg.isFinite() || !heightCm.isFinite() || weightKg <= 0 || heightCm <= 0) return null
        val heightM = heightCm / 100.0
        return weightKg / (heightM * heightM)
    }

    fun isUnderweight(bmi: Double?): Boolean = bmi != null && bmi < BMI_UNDERWEIGHT

    fun needsAnomalyConfirmation(newWeightKg: Double, recentWeightKg: Double?, isFirst: Boolean): Boolean {
        if (isFirst || recentWeightKg == null) return false
        return kotlin.math.abs(newWeightKg - recentWeightKg) > 3.0
    }
}

object PlanPhaseCalculator {
    const val DURATION_WEEKS = 12
    const val DURATION_DAYS = 84L

    /** 返回计划第几周（从 1 起），超过 12 周仍按实际经过周数返回。 */
    fun weekFor(startEpochDay: Long, todayEpochDay: Long): Int {
        val elapsed = ChronoUnit.DAYS.between(LocalDate.ofEpochDay(startEpochDay), LocalDate.ofEpochDay(todayEpochDay))
        return if (elapsed < 0) 1 else (elapsed / 7L).toInt() + 1
    }

    fun phaseForWeek(week: Int): Phase? = Phase.entries.firstOrNull { week in it.range }

    fun isFinished(startEpochDay: Long, todayEpochDay: Long): Boolean =
        todayEpochDay - startEpochDay >= DURATION_DAYS
}
