package com.joont.loseweight.domain.rules

import org.junit.Assert.assertEquals
import org.junit.Test

class ExerciseCalculatorTest {
    @Test
    fun `步行三十分钟按 MET 公式估算`() {
        assertEquals(110, ExerciseCalculator.estimateKcal(met = 3.5, weightKg = 60.0, minutes = 30))
    }

    @Test
    fun `慢跑四十五分钟使用最近体重并四舍五入`() {
        assertEquals(340, ExerciseCalculator.estimateKcal(met = 7.0, weightKg = 61.7, minutes = 45))
    }

    @Test
    fun `半点结果向上取整`() {
        assertEquals(53, ExerciseCalculator.estimateKcal(met = 5.0, weightKg = 60.0, minutes = 10))
    }

    @Test
    fun `零时长消耗为零`() {
        assertEquals(0, ExerciseCalculator.estimateKcal(met = 6.0, weightKg = 60.0, minutes = 0))
    }
}
