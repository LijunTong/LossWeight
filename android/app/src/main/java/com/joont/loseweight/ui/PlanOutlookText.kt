package com.joont.loseweight.ui

import com.joont.loseweight.domain.rules.PlanOutlook
import java.util.Locale

data class PlanOutlookText(
    val trajectory: String,
    val goalGap: String,
    val disclaimer: String,
)

internal fun planOutlookText(outlook: PlanOutlook): PlanOutlookText {
    val estimated = "%.1f".format(Locale.US, outlook.estimatedWeightAfter12WeeksKg)
    val goal = "%.1f".format(Locale.US, outlook.goalWeightKg)
    val gap = if (outlook.reachesGoalWithin12Weeks) {
        "目标 $goal kg · 12 周可达"
    } else {
        "目标 $goal kg · 12 周后约差 ${"%.1f".format(Locale.US, outlook.remainingAfter12WeeksKg)} kg"
    }
    return PlanOutlookText(
        trajectory = "每周约减 ${"%.1f".format(Locale.US, outlook.predictedWeeklyKg)} kg · 12 周约 $estimated kg · 累计约减 ${"%.1f".format(Locale.US, outlook.predicted12WeekLossKg)} kg",
        goalGap = gap,
        disclaimer = "仅为估算，不保证实际变化。",
    )
}

internal fun planOutlookCompact(outlook: PlanOutlook): String {
    val estimated = "%.1f".format(Locale.US, outlook.estimatedWeightAfter12WeeksKg)
    return if (outlook.reachesGoalWithin12Weeks) {
        "12 周预计 $estimated kg · 目标 ${"%.1f".format(Locale.US, outlook.goalWeightKg)} kg"
    } else {
        "12 周预计 $estimated kg · 距目标 ${"%.1f".format(Locale.US, outlook.remainingAfter12WeeksKg)} kg"
    }
}
