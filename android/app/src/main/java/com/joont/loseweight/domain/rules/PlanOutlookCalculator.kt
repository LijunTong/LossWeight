package com.joont.loseweight.domain.rules

import com.joont.loseweight.domain.model.DailyTargets
import kotlin.math.max

data class PlanOutlook(
    val startWeightKg: Double,
    val goalWeightKg: Double,
    val predictedWeeklyKg: Double,
    val predicted12WeekLossKg: Double,
    val estimatedWeightAfter12WeeksKg: Double,
    val remainingAfter12WeeksKg: Double,
    val reachesGoalWithin12Weeks: Boolean,
)

object PlanOutlookCalculator {
    private const val REACHED_EPSILON_KG = 1e-6

    fun forTargets(startWeightKg: Double, goalWeightKg: Double, targets: DailyTargets): PlanOutlook? =
        forDeficit(startWeightKg, goalWeightKg, targets.deficitKcal)

    fun forDeficit(startWeightKg: Double, goalWeightKg: Double, dailyDeficitKcal: Double): PlanOutlook? {
        if (!startWeightKg.isFinite() || startWeightKg <= 0.0) return null
        if (!goalWeightKg.isFinite() || goalWeightKg <= 0.0 || goalWeightKg >= startWeightKg) return null
        if (!dailyDeficitKcal.isFinite() || dailyDeficitKcal < 0.0) return null
        val weeklyLoss = dailyDeficitKcal * 7.0 / EnergyPlanCalculator.KCAL_PER_KG_FAT
        val twelveWeekLoss = dailyDeficitKcal * EnergyPlanCalculator.PLAN_DAYS / EnergyPlanCalculator.KCAL_PER_KG_FAT
        val estimated = startWeightKg - twelveWeekLoss
        if (!estimated.isFinite() || estimated <= 0.0) return null
        val rawRemaining = estimated - goalWeightKg
        val reached = rawRemaining <= REACHED_EPSILON_KG
        return PlanOutlook(
            startWeightKg = startWeightKg,
            goalWeightKg = goalWeightKg,
            predictedWeeklyKg = weeklyLoss,
            predicted12WeekLossKg = twelveWeekLoss,
            estimatedWeightAfter12WeeksKg = estimated,
            remainingAfter12WeeksKg = max(0.0, rawRemaining),
            reachesGoalWithin12Weeks = reached,
        )
    }
}
