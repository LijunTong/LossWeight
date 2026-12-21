package com.joont.loseweight.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TodayBudgetDisplayTest {
    @Test
    fun `未超额显示剩余预算且没有超出值`() {
        assertEquals(TodayBudgetDisplay(remainingKcal = 100, overKcal = null), todayBudgetDisplay(1540, 1440))
        assertEquals(TodayBudgetDisplay(remainingKcal = 0, overKcal = null), todayBudgetDisplay(1540, 1540))
    }

    @Test
    fun `超额时剩余预算归零并单独显示超出量`() {
        assertEquals(TodayBudgetDisplay(remainingKcal = 0, overKcal = 821), todayBudgetDisplay(1540, 2361))
        assertNull(TodayBudgetDisplay(remainingKcal = 1, overKcal = null).overKcal)
    }
}
