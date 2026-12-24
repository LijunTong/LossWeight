package com.joont.loseweight.domain.rules

data class DailyAverageSummary(
    val average: Double?,
    val recordedDays: Int,
)

/**
 * 行为记录的日均只对“有记录的日子”求平均。
 * 没有记录的日子不等于当天摄入 0 kcal 或饮水 0 ml，不能进入分母。
 */
object DailyAverageCalculator {
    fun forRange(byDay: Map<Long, Number>, epochDays: LongRange): DailyAverageSummary {
        val recorded = epochDays.mapNotNull { day ->
            byDay[day]?.toDouble()?.takeIf { it.isFinite() && it >= 0.0 }
        }
        return DailyAverageSummary(
            average = recorded.takeIf { it.isNotEmpty() }?.average(),
            recordedDays = recorded.size,
        )
    }
}
