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

data class WeightGoalProgress(
    val startKg: Double,
    val currentKg: Double,
    val goalKg: Double,
    /** 相对起点减少的体重；变重时为负。 */
    val lostKg: Double,
    /** 沿目标方向还需的体重；已达成时为 0 或负。 */
    val remainingKg: Double,
    val fraction: Float,
    val isReached: Boolean,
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

    /**
     * 只返回窗口内最早与实际最新读数的差值，供 AI 解释原始记录变化。
     * 它不替代 7 日窗口均值、周变化率或计划调整判断。
     */
    fun observedRangeChange(readings: List<WeightReading>, endEpochDay: Long, days: Long = 14L): Double? {
        require(days > 0) { "窗口天数必须为正" }
        val start = endEpochDay - days + 1
        val valid = readings
            .filter { it.epochDay in start..endEpochDay && it.weightKg.isFinite() && it.weightKg > 0.0 }
            .sortedBy { it.epochDay }
        if (valid.size < 2) return null
        return valid.last().weightKg - valid.first().weightKg
    }

    fun movingAverageSeries(readings: List<WeightReading>, endDate: LocalDate, days: Int): List<Pair<LocalDate, Double?>> {
        require(days >= 0) { "展示天数不能为负" }
        return (0..days).map { offset ->
            val date = endDate.minusDays(offset.toLong())
            date to recentMean(readings, date).meanKg
        }.sortedBy { it.first }
    }

    /**
     * 仅在真实称重日返回展示用的 7 日均值：该日及前 6 个自然日内至少两次有效称重才画点。
     * 单次称重没有可展示的平滑趋势，不用原始值冒充均线。
     */
    fun movingAverageAtReadings(readings: List<WeightReading>, days: Long = WINDOW_DAYS): List<WeightReading> {
        require(days > 0) { "窗口天数必须为正" }
        val daysWithReadings = readings
            .filter { it.weightKg.isFinite() && it.weightKg > 0.0 }
            .map { it.epochDay }
            .distinct()
            .sorted()
        return daysWithReadings.mapNotNull { epochDay ->
            val window = meanForWindow(readings, epochDay, days)
            window.meanKg?.takeIf { window.validReadings >= 2 }?.let { WeightReading(epochDay, it) }
        }
    }

    fun bmi(weightKg: Double, heightCm: Double): Double? {
        if (!weightKg.isFinite() || !heightCm.isFinite() || weightKg <= 0 || heightCm <= 0) return null
        val heightM = heightCm / 100.0
        return weightKg / (heightM * heightM)
    }

    fun isUnderweight(bmi: Double?): Boolean = bmi != null && bmi < BMI_UNDERWEIGHT

    /** 起点 → 当前 → 目标的展示进度；不参与预算或计划调整。 */
    fun goalProgress(startKg: Double, currentKg: Double, goalKg: Double): WeightGoalProgress? {
        if (!startKg.isFinite() || !currentKg.isFinite() || !goalKg.isFinite()) return null
        if (startKg <= 0.0 || currentKg <= 0.0 || goalKg <= 0.0) return null
        val losing = goalKg <= startKg
        val span = if (losing) startKg - goalKg else goalKg - startKg
        val moved = if (losing) startKg - currentKg else currentKg - startKg
        val remaining = if (losing) currentKg - goalKg else goalKg - currentKg
        val fraction = if (span <= 1e-9) {
            if (remaining <= 0.0) 1f else 0f
        } else {
            (moved / span).toFloat().coerceIn(0f, 1f)
        }
        return WeightGoalProgress(
            startKg = startKg,
            currentKg = currentKg,
            goalKg = goalKg,
            lostKg = startKg - currentKg,
            remainingKg = remaining,
            fraction = fraction,
            isReached = remaining <= 0.0,
        )
    }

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
