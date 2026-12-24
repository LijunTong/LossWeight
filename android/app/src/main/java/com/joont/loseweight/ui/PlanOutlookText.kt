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
        "你的目标是 $goal kg，按当前计划估算，12 周内可以达到；达到后请重新评估维持，不要继续追低。"
    } else {
        "你的目标是 $goal kg，12 周后预计还差约 ${"%.1f".format(Locale.US, outlook.remainingAfter12WeeksKg)} kg；届时可以再评估，不必现在把目标定得更低。"
    }
    return PlanOutlookText(
        trajectory = "按当前计划，每周约减 ${"%.1f".format(Locale.US, outlook.predictedWeeklyKg)} kg，12 周预计到约 $estimated kg（累计约减 ${"%.1f".format(Locale.US, outlook.predicted12WeekLossKg)} kg）。",
        goalGap = gap,
        disclaimer = "这只是按每日预算做的估算，不保证实际体重变化。",
    )
}

internal fun planOutlookCompact(outlook: PlanOutlook): String {
    val estimated = "%.1f".format(Locale.US, outlook.estimatedWeightAfter12WeeksKg)
    return if (outlook.reachesGoalWithin12Weeks) {
        "12 周预计到约 $estimated kg · 估算可达目标 ${"%.1f".format(Locale.US, outlook.goalWeightKg)} kg"
    } else {
        "12 周预计到约 $estimated kg · 届时距目标还差约 ${"%.1f".format(Locale.US, outlook.remainingAfter12WeeksKg)} kg"
    }
}
