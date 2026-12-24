package com.joont.loseweight.ui

import com.joont.loseweight.domain.rules.DailyAverageSummary
import kotlin.math.roundToInt

private fun trendAverageText(
    summary: DailyAverageSummary,
    unit: String,
    goalLabel: String,
    goalValue: Int,
): String {
    val goal = "$goalLabel ${formatKcal(goalValue)} $unit"
    val average = summary.average
    return if (average == null) {
        "暂无记录 / $goal"
    } else {
        "已记录日均 ${formatKcal(average.roundToInt())} / $goal"
    }
}

internal fun trendIntakeAverageText(summary: DailyAverageSummary, budgetKcal: Int): String =
    trendAverageText(summary, unit = "kcal", goalLabel = "预算", goalValue = budgetKcal)

internal fun trendWaterAverageText(summary: DailyAverageSummary, waterGoalMl: Int): String =
    trendAverageText(summary, unit = "ml", goalLabel = "目标", goalValue = waterGoalMl)
