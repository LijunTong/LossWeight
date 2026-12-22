package com.joont.loseweight.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class BudgetRingTest {
    @Test
    fun `没有摄入时三个槽位都不填充`() {
        val fractions = budgetRingFillFractions(0.0, 0.0, 0.0, 90.0, 200.0, 60.0)

        assertEquals(listOf(0f, 0f, 0f), fractions)
    }

    @Test
    fun `每个槽位只按对应营养素完成自身目标的比例填充`() {
        val fractions = budgetRingFillFractions(45.0, 100.0, 30.0, 90.0, 200.0, 60.0)

        assertEquals(listOf(0.5f, 0.5f, 0.5f), fractions)
    }

    @Test
    fun `单个营养素超标只截断自己的槽位且目标缺失时为空`() {
        val fractions = budgetRingFillFractions(180.0, 50.0, 30.0, 90.0, 200.0, 0.0)

        assertEquals(listOf(1f, 0.25f, 0f), fractions)
    }

    @Test
    fun `目标为零或负数时不填充避免除零`() {
        assertEquals(listOf(0f, 0f, 0f), budgetRingFillFractions(45.0, 100.0, 30.0, 0.0, -1.0, 0.0))
    }
}
