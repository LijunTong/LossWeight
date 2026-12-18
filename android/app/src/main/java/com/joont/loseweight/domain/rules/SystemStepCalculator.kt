package com.joont.loseweight.domain.rules

import kotlin.math.roundToInt

/** TYPE_STEP_COUNTER 是设备开机以来的累计步数，需与基线比较折算当天步数。 */
data class StepCounterReading(val epochDay: Long, val totalSteps: Float)

/**
 * 计步基线。
 * - dayStartTotal：当天起点累计值，用于折算「当天步数」总量。
 * - lastTotal：最近一次有效读数，跨天时作为新一天的起点（近似覆盖跨零点小段，避免整日漏计）。
 */
data class StepCounterBaseline(val epochDay: Long, val dayStartTotal: Float, val lastTotal: Float)

data class StepCounterResult(val stepsToday: Int, val baseline: StepCounterBaseline)

/** PRD FR-06：把开机累计步数折算为当天步数，供手动降级与系统计步共用同一套规则。 */
object SystemStepCalculator {
    private const val MAX_STEPS = 200_000

    fun dailySteps(reading: StepCounterReading, previous: StepCounterBaseline?): StepCounterResult {
        if (!reading.totalSteps.isFinite() || reading.totalSteps < 0f) {
            return StepCounterResult(0, previous ?: StepCounterBaseline(reading.epochDay, 0f, 0f))
        }
        // 首次读数或设备重启（累计变小）：以当前读数为当天起点，步数从 0 起算。
        if (previous == null || reading.totalSteps < previous.lastTotal) {
            val base = StepCounterBaseline(reading.epochDay, reading.totalSteps, reading.totalSteps)
            return StepCounterResult(0, base)
        }
        // 跨天：用昨日末读数作为今日起点；同日用当天起点。两者都推进 lastTotal。
        val start = if (reading.epochDay > previous.epochDay) previous.lastTotal else previous.dayStartTotal
        val steps = ((reading.totalSteps - start).roundToInt()).coerceIn(0, MAX_STEPS)
        val base = StepCounterBaseline(
            epochDay = reading.epochDay,
            dayStartTotal = if (reading.epochDay > previous.epochDay) previous.lastTotal else previous.dayStartTotal,
            lastTotal = reading.totalSteps,
        )
        return StepCounterResult(steps, base)
    }
}
