package com.joont.loseweight.ui

import com.joont.loseweight.domain.model.MealType
import org.junit.Assert.assertEquals
import org.junit.Test

class TodayRhythmPercentTest {
    @Test
    fun `进度百分比四舍五入对齐设计稿示例`() {
        assertEquals(53, rhythmPercent(800, 1500))
        assertEquals(47, rhythmPercent(700, 1500))
        assertEquals(78, rhythmPercent(6200, 8000))
        assertEquals(23, rhythmPercent(1800, 8000))
    }

    @Test
    fun `达标为一百且超额不封顶`() {
        assertEquals(100, rhythmPercent(1500, 1500))
        assertEquals(130, rhythmPercent(1300, 1000))
        assertEquals(0, rhythmPercent(0, 1500))
    }

    @Test
    fun `四餐列按早餐午餐晚餐加餐排列`() {
        assertEquals(
            listOf(MealType.BREAKFAST, MealType.LUNCH, MealType.DINNER, MealType.SNACK),
            TodayMealDisplayOrder,
        )
    }
}
