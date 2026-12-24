package com.joont.loseweight.domain.rules

object DailyBudgetRules {
    /** 至少记下两顿正餐，才把已记录热量拿来和全天预算对比，避免把漏记的一餐当成真实余额。 */
    const val MIN_LOGGED_MAIN_MEALS_FOR_WHOLE_DAY = 2

    enum class IntakeStage {
        NO_FOOD_RECORD,
        PARTIAL,
        COMPARABLE,
    }

    data class BudgetDisplay(
        val remainingKcal: Int,
        val overKcal: Int?,
    )

    data class IntakeStatus(
        val stage: IntakeStage,
        val recordedKcal: Int,
        val budget: BudgetDisplay?,
    )

    fun hasEnoughForWholeDay(foodEntryCount: Int, loggedMainMealCount: Int): Boolean =
        foodEntryCount > 0 && loggedMainMealCount >= MIN_LOGGED_MAIN_MEALS_FOR_WHOLE_DAY

    fun intakeStatus(
        targetKcal: Int,
        consumedKcal: Int,
        foodEntryCount: Int,
        loggedMainMealCount: Int,
    ): IntakeStatus {
        val stage = when {
            foodEntryCount <= 0 -> IntakeStage.NO_FOOD_RECORD
            targetKcal <= 0 || !hasEnoughForWholeDay(foodEntryCount, loggedMainMealCount) -> IntakeStage.PARTIAL
            else -> IntakeStage.COMPARABLE
        }
        return IntakeStatus(
            stage = stage,
            recordedKcal = consumedKcal.coerceAtLeast(0),
            budget = if (stage == IntakeStage.COMPARABLE) display(targetKcal, consumedKcal) else null,
        )
    }

    fun display(targetKcal: Int, consumedKcal: Int): BudgetDisplay {
        val balance = targetKcal - consumedKcal
        return BudgetDisplay(
            remainingKcal = balance.coerceAtLeast(0),
            overKcal = (-balance).takeIf { balance < 0 },
        )
    }
}
