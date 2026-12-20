package com.joont.loseweight.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MealTypeTest {
    @Test
    fun `AI 返回中英文与小写餐次统一归一化`() {
        assertEquals(MealType.BREAKFAST, MealType.fromAiValue("breakfast"))
        assertEquals(MealType.LUNCH, MealType.fromAiValue("lunch"))
        assertEquals(MealType.LUNCH, MealType.fromAiValue("午餐"))
        assertEquals(MealType.DINNER, MealType.fromAiValue("晚饭"))
        assertEquals(MealType.SNACK, MealType.fromAiValue("加餐"))
        assertNull(MealType.fromAiValue("unknown"))
        assertNull(MealType.fromAiValue(null))
    }
}
