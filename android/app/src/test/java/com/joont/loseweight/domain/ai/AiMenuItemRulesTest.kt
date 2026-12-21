package com.joont.loseweight.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AiMenuItemRulesTest {
    @Test
    fun `已确认食物按克数换算为每百克菜品`() {
        val values = AiMenuItemRules.fromDraft(
            FoodDraft(
                date = null,
                meal = "LUNCH",
                name = "炸酱面",
                grams = 300.0,
                kcal = 680.0,
                proteinG = 22.0,
                fatG = 28.0,
                carbsG = 90.0,
            ),
        )!!
        assertEquals("炸酱面", values.name)
        assertEquals(226.7, values.kcalPer100g, 0.0)
        assertEquals(7.3, values.proteinPer100g, 0.0)
        assertEquals(300.0, values.portionGrams, 0.0)
    }

    @Test
    fun `缺克数或营养值的草稿不能加入菜单`() {
        assertNull(
            AiMenuItemRules.fromDraft(
                FoodDraft(null, "LUNCH", "炸酱面", null, 680.0, 22.0, 28.0, 90.0),
            ),
        )
        assertNull(
            AiMenuItemRules.fromDraft(
                FoodDraft(null, "LUNCH", "炸酱面", 300.0, null, 22.0, 28.0, 90.0),
            ),
        )
    }

    @Test
    fun `每百克超出可保存范围或名称过长时不能加入菜单`() {
        assertNull(
            AiMenuItemRules.fromDraft(
                FoodDraft(null, "LUNCH", "炸鸡", 1.0, 5000.0, 20.0, 30.0, 40.0),
            ),
        )
        assertNull(
            AiMenuItemRules.fromDraft(
                FoodDraft(null, "LUNCH", "长".repeat(201), 300.0, 680.0, 22.0, 28.0, 90.0),
            ),
        )
    }
}
