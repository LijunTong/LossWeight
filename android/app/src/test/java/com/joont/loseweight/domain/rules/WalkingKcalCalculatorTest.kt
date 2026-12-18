package com.joont.loseweight.domain.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class WalkingKcalCalculatorTest {
    @Test
    fun `步数按每分钟一百步折算整分钟向下取整`() {
        assertEquals(60, WalkingKcalCalculator.equivalentMinutes(6000))
        assertEquals(1, WalkingKcalCalculator.equivalentMinutes(100))
        assertEquals(0, WalkingKcalCalculator.equivalentMinutes(99))
        assertEquals(0, WalkingKcalCalculator.equivalentMinutes(0))
    }

    @Test
    fun `六千步六十公斤折算约二百二十一卡`() {
        assertEquals(221, WalkingKcalCalculator.estimateKcal(6000, 60.0))
    }

    @Test
    fun `一万步七十公斤折算四百二十九卡`() {
        assertEquals(429, WalkingKcalCalculator.estimateKcal(10000, 70.0))
    }

    @Test
    fun `不足一分钟与零步消耗为零`() {
        assertEquals(0, WalkingKcalCalculator.estimateKcal(99, 60.0))
        assertEquals(0, WalkingKcalCalculator.estimateKcal(0, 60.0))
    }

    @Test
    fun `负步数被拒绝`() {
        assertThrows(IllegalArgumentException::class.java) { WalkingKcalCalculator.equivalentMinutes(-1) }
        assertThrows(IllegalArgumentException::class.java) { WalkingKcalCalculator.estimateKcal(-1, 60.0) }
    }

    @Test
    fun `无效体重被拒绝`() {
        assertThrows(IllegalArgumentException::class.java) { WalkingKcalCalculator.estimateKcal(100, 0.0) }
        assertThrows(IllegalArgumentException::class.java) { WalkingKcalCalculator.estimateKcal(100, Double.NaN) }
    }
}
