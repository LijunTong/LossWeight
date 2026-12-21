package com.joont.loseweight.domain.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DailyBudgetRulesTest {
    @Test
    fun `未超额时返回剩余预算`() {
        assertEquals(
            DailyBudgetRules.BudgetDisplay(remainingKcal = 300, overKcal = null),
            DailyBudgetRules.display(targetKcal = 1500, consumedKcal = 1200),
        )
    }

    @Test
    fun `刚好达到目标时剩余为零且不显示超额`() {
        assertEquals(
            DailyBudgetRules.BudgetDisplay(remainingKcal = 0, overKcal = null),
            DailyBudgetRules.display(targetKcal = 1500, consumedKcal = 1500),
        )
        assertNull(DailyBudgetRules.BudgetDisplay(remainingKcal = 1, overKcal = null).overKcal)
    }

    @Test
    fun `超出目标时剩余归零并单独返回超出量`() {
        assertEquals(
            DailyBudgetRules.BudgetDisplay(remainingKcal = 0, overKcal = 210),
            DailyBudgetRules.display(targetKcal = 1500, consumedKcal = 1710),
        )
    }
}
