package com.joont.loseweight.domain.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DailyIntakeStatusTest {
    @Test
    fun `空记录时只显示已记录零且不推测全天摄入`() {
        val status = DailyBudgetRules.intakeStatus(
            targetKcal = 1500, consumedKcal = 0, foodEntryCount = 0, loggedMainMealCount = 0,
        )

        assertEquals(DailyBudgetRules.IntakeStage.NO_FOOD_RECORD, status.stage)
        assertEquals(0, status.recordedKcal)
        assertNull(status.budget)
    }

    @Test
    fun `只记一条早餐时不显示预算余额和营养素进度`() {
        val status = DailyBudgetRules.intakeStatus(
            targetKcal = 1500, consumedKcal = 300, foodEntryCount = 1, loggedMainMealCount = 1,
        )

        assertEquals(DailyBudgetRules.IntakeStage.PARTIAL, status.stage)
        assertEquals(300, status.recordedKcal)
        assertNull(status.budget)
    }

    @Test
    fun `两个正餐已记录时才允许对比全天预算`() {
        val status = DailyBudgetRules.intakeStatus(
            targetKcal = 1500, consumedKcal = 900, foodEntryCount = 3, loggedMainMealCount = 2,
        )

        assertEquals(DailyBudgetRules.IntakeStage.COMPARABLE, status.stage)
        assertEquals(900, status.recordedKcal)
        assertEquals(DailyBudgetRules.BudgetDisplay(remainingKcal = 600, overKcal = null), status.budget)
    }

    @Test
    fun `没有有效目标时不把已记录热量解释成预算余额`() {
        val status = DailyBudgetRules.intakeStatus(
            targetKcal = 0, consumedKcal = 900, foodEntryCount = 3, loggedMainMealCount = 2,
        )

        assertEquals(DailyBudgetRules.IntakeStage.PARTIAL, status.stage)
        assertNull(status.budget)
    }
}
