package com.joont.loseweight.domain.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NextMealAdvisorTest {
    @Test
    fun `预算充足时给均衡搭配与宏观估算`() {
        val result = NextMealAdvisor.advise(1500, 500, 90, 25.0)
        assertEquals("下一顿，可以这样搭", result.title)
        assertEquals(450..500, result.estimatedKcal)
        assertEquals(25..30, result.estimatedProteinG)
        assertTrue(result.detail.contains("蛋白质还可以补一点"))
    }

    @Test
    fun `剩余预算减少时估算范围随预算收紧`() {
        val balanced = NextMealAdvisor.advise(1500, 1100, 90, 90.0)
        assertEquals(280..400, balanced.estimatedKcal)
        assertTrue(!balanced.detail.contains("还可以补一点"))

        val light = NextMealAdvisor.advise(1500, 1300, 90, 90.0)
        assertEquals(150..200, light.estimatedKcal)

        val small = NextMealAdvisor.advise(1500, 1400, 90, 90.0)
        assertEquals(80..100, small.estimatedKcal)
    }

    @Test
    fun `剩余不足八十千卡时不硬给热量估算`() {
        val result = NextMealAdvisor.advise(1500, 1450, 90, 90.0)
        assertNull(result.estimatedKcal)
        assertEquals(5..10, result.estimatedProteinG)
    }

    @Test
    fun `超预算时照常吃饭且不建议跳餐或补偿`() {
        val result = NextMealAdvisor.advise(1500, 1700, 90, 100.0)
        assertEquals("下一餐照常吃", result.title)
        assertTrue(result.detail.contains("不需要跳餐或补偿性节食"))
        assertNull(result.estimatedKcal)
        assertNull(result.estimatedProteinG)
    }

    @Test
    fun `刚好用完预算也不建议补偿`() {
        val result = NextMealAdvisor.advise(1500, 1500, 90, 85.0)
        assertEquals("下一餐照常吃", result.title)
        assertTrue(result.detail.contains("不需要跳餐或补偿"))
        assertNull(result.estimatedKcal)
    }
}
