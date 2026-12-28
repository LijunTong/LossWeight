package com.joont.loseweight.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FoodSourceLabelsTest {
    @Test
    fun aiEstimateAlwaysCarriesReferenceOnlyLabel() {
        assertTrue(FoodSourceLabels.isAiEstimate("ai_estimate"))
        assertEquals("AI 估算 · 仅供参考", FoodSourceLabels.text("ai_estimate"))
        assertEquals("USDA 数据 · 仅供参考", FoodSourceLabels.text("usda_fdc"))
        assertEquals("配方估算 · 仅供参考", FoodSourceLabels.text("recipe_estimate"))
        assertFalse(FoodSourceLabels.isAiEstimate("usda_fdc"))
        assertFalse(FoodSourceLabels.isAiEstimate("recipe_estimate"))
    }

    @Test
    fun customAndLegacySourcesAreNotMislabeledAsAi() {
        assertFalse(FoodSourceLabels.isAiEstimate("user_input"))
        assertEquals("我的自定义食物", FoodSourceLabels.text("user_input"))
        assertEquals("来源未记录", FoodSourceLabels.text(null))
        assertEquals("来源未记录", FoodSourceLabels.text("  "))
        assertEquals("其他来源", FoodSourceLabels.text("imported"))
    }

    @Test
    fun recordRowsOmitSourcesThatWereNeverStored() {
        assertEquals("AI 估算 · 仅供参考", FoodSourceLabels.textOrNull("ai_estimate"))
        assertEquals("USDA 数据 · 仅供参考", FoodSourceLabels.textOrNull("usda_fdc"))
        assertEquals("配方估算 · 仅供参考", FoodSourceLabels.textOrNull("recipe_estimate"))
        assertEquals("我的自定义食物", FoodSourceLabels.textOrNull("user_input"))
        assertEquals("其他来源", FoodSourceLabels.textOrNull("imported"))
        assertEquals(null, FoodSourceLabels.textOrNull(null))
        assertEquals(null, FoodSourceLabels.textOrNull("  "))
    }
}
