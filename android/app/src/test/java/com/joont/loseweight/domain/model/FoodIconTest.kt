package com.joont.loseweight.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class FoodIconTest {
    @Test
    fun `提供十三类食物图标且默认回退到其他`() {
        assertEquals(
            listOf("RICE", "NOODLES", "SOUP", "SET_MEAL", "DIMSUM", "BREAD", "FAST_FOOD", "DISH", "VEGETABLE", "FRUIT", "DESSERT", "DRINK", "OTHER"),
            FoodIcon.entries.map { it.name },
        )
        assertEquals(FoodIcon.OTHER, FoodIcon.DEFAULT)
        assertEquals(13, FoodIcon.entries.size)
    }

    @Test
    fun `缺失未知或大小写不匹配的旧值不会猜测类别`() {
        listOf(null, "", "rice", "UNKNOWN", "饭").forEach { raw ->
            assertEquals("raw=$raw", FoodIcon.OTHER, FoodIcon.fromStored(raw))
        }
        FoodIcon.entries.forEach { assertEquals(it, FoodIcon.fromStored(it.name)) }
    }
}
