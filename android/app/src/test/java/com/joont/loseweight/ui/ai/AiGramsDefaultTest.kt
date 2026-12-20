package com.joont.loseweight.ui.ai

import com.joont.loseweight.domain.ai.FoodDraft
import org.junit.Assert.assertEquals
import org.junit.Test

class AiGramsDefaultTest {
    private fun draft(name: String) = FoodDraft(
        date = null,
        meal = "LUNCH",
        name = name,
        grams = null,
        kcal = 680.0,
        proteinG = 22.0,
        fatG = 28.0,
        carbsG = 90.0,
    )

    @Test
    fun `优先取 AI 文本中的克数范围中间值`() {
        assertEquals("275", defaultFoodGrams("手擀面煮熟约 250-300 g，油量按常见做法估计。", draft("炸酱面")))
    }

    @Test
    fun `没有克数范围时使用单值或食物名估算`() {
        assertEquals("180", defaultFoodGrams("这碗面约 180 g。", draft("炸酱面")))
        assertEquals("300", defaultFoodGrams("按一碗估算。", draft("炸酱面")))
        assertEquals("60", defaultFoodGrams("按一个估算。", draft("煎蛋")))
        assertEquals("200", defaultFoodGrams("按一份估算。", draft("青菜")))
    }
}
