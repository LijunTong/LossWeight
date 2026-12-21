package com.joont.loseweight.domain.rules

object DailyBudgetRules {
    data class BudgetDisplay(
        val remainingKcal: Int,
        val overKcal: Int?,
    )

    fun display(targetKcal: Int, consumedKcal: Int): BudgetDisplay {
        val balance = targetKcal - consumedKcal
        return BudgetDisplay(
            remainingKcal = balance.coerceAtLeast(0),
            overKcal = (-balance).takeIf { balance < 0 },
        )
    }
}
