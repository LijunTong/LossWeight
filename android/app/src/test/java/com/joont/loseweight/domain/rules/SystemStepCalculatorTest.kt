package com.joont.loseweight.domain.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SystemStepCalculatorTest {
    @Test
    fun `首次读数建立基线且当天步数为零`() {
        val result = SystemStepCalculator.dailySteps(
            StepCounterReading(epochDay = 100, totalSteps = 5234.0f),
            previous = null,
        )!!
        assertEquals(0, result.stepsToday)
        assertEquals(StepCounterBaseline(100, 5234.0f, 5234.0f), result.baseline)
    }

    @Test
    fun `同日累计增加按当天起点折算步数并推进末读数`() {
        val previous = StepCounterBaseline(100, 5234.0f, 5489.0f)
        val result = SystemStepCalculator.dailySteps(
            StepCounterReading(epochDay = 100, totalSteps = 5710.0f),
            previous = previous,
        )!!
        assertEquals(476, result.stepsToday)
        assertEquals(StepCounterBaseline(100, 5234.0f, 5710.0f), result.baseline)
    }

    @Test
    fun `跨天用昨日末读数作今日起点而非从零开始`() {
        val result = SystemStepCalculator.dailySteps(
            StepCounterReading(epochDay = 101, totalSteps = 5900.0f),
            previous = StepCounterBaseline(100, 5234.0f, 5489.0f),
        )!!
        assertEquals(411, result.stepsToday)
        assertEquals(StepCounterBaseline(101, 5489.0f, 5900.0f), result.baseline)
    }

    @Test
    fun `设备重启累计变小则重置基线且步数从零开始`() {
        val result = SystemStepCalculator.dailySteps(
            StepCounterReading(epochDay = 100, totalSteps = 180.0f),
            previous = StepCounterBaseline(100, 5234.0f, 5489.0f),
        )!!
        assertEquals(0, result.stepsToday)
        assertEquals(StepCounterBaseline(100, 180.0f, 180.0f), result.baseline)
    }

    @Test
    fun `同日多次读数在当天起点之上累加`() {
        var baseline: StepCounterBaseline? = null
        baseline = SystemStepCalculator.dailySteps(StepCounterReading(100, 100.0f), baseline)!!.baseline
        val r1 = SystemStepCalculator.dailySteps(StepCounterReading(100, 150.0f), baseline)!!
        val r2 = SystemStepCalculator.dailySteps(StepCounterReading(100, 175.0f), r1.baseline)!!
        assertEquals(50, r1.stepsToday)
        assertEquals(75, r2.stepsToday)
    }

    @Test
    fun `无效累计读数被忽略且不产生新基线`() {
        val previous = StepCounterBaseline(100, 5234.0f, 5489.0f)
        val nan = SystemStepCalculator.dailySteps(StepCounterReading(100, Float.NaN), previous)
        val negative = SystemStepCalculator.dailySteps(StepCounterReading(100, -1.0f), previous)
        val infinite = SystemStepCalculator.dailySteps(StepCounterReading(100, Float.POSITIVE_INFINITY), null)
        assertNull(nan)
        assertNull(negative)
        assertNull(infinite)
    }

    @Test
    fun `早于基线的乱序读数被忽略`() {
        val previous = StepCounterBaseline(101, 8000.0f, 8300.0f)
        val stale = SystemStepCalculator.dailySteps(StepCounterReading(100, 7900.0f), previous)
        assertNull(stale)
    }

    @Test
    fun `超大差值钳制到二十万步`() {
        val result = SystemStepCalculator.dailySteps(
            StepCounterReading(100, 500_000.0f),
            StepCounterBaseline(100, 0.0f, 0.0f),
        )!!
        assertEquals(200_000, result.stepsToday)
    }

    @Test
    fun `午夜后无新读数前的跨天起点来自昨日末读数`() {
        // 昨天最后一次读数是 8000；跨天首读 8300，应算 300 步而非整日清零。
        val result = SystemStepCalculator.dailySteps(
            StepCounterReading(101, 8300.0f),
            StepCounterBaseline(100, 3000.0f, 8000.0f),
        )!!
        assertEquals(300, result.stepsToday)
        assertEquals(StepCounterBaseline(101, 8000.0f, 8300.0f), result.baseline)
    }
}
