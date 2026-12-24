package com.joont.loseweight.ui

import com.joont.loseweight.domain.rules.DailyAverageSummary
import kotlin.math.roundToInt

data class TrendAverageText(
    val headline: String,
    val supporting: String?,
)

private fun trendAverageText(
    summary: DailyAverageSummary,
    unit: String,
    goalLabel: String,
    goalValue: Int,
): TrendAverageText {
    val goal = "$goalLabel ${formatKcal(goalValue)} $unit"
    val average = summary.average
    return if (average == null) {
        TrendAverageText(
            headline = "暂无记录 / $goal",
            supporting = "未记录日不按 0 计入平均",
        )
    } else {
        TrendAverageText(
            headline = "已记录日均 ${formatKcal(average.roundToInt())} / $goal",
            supporting = "仅按有记录的 ${summary.recordedDays} 天计算，未记录日不计入",
        )
    }
}

internal fun trendIntakeAverageText(summary: DailyAverageSummary, budgetKcal: Int): TrendAverageText =
    trendAverageText(summary, unit = "kcal", goalLabel = "预算", goalValue = budgetKcal)

internal fun trendWaterAverageText(summary: DailyAverageSummary, waterGoalMl: Int): TrendAverageText =
    trendAverageText(summary, unit = "ml", goalLabel = "目标", goalValue = waterGoalMl)
