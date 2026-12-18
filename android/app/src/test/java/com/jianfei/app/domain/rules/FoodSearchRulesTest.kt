package com.jianfei.app.domain.rules

import org.junit.Assert.assertEquals
import org.junit.Test

class FoodSearchRulesTest {
    private val candidates = listOf(
        FoodSearchCandidate("plain", "原味燕麦", emptyList(), "GRAIN", false, 0, 0),
        FoodSearchCandidate("frequent", "牛奶", listOf("milk"), "DAIRY", false, 8, 100),
        FoodSearchCandidate("favorite", "燕麦片", listOf("oats"), "GRAIN", true, 0, 0),
        FoodSearchCandidate("prefix", "燕麦粥", emptyList(), "DISH", false, 0, 0),
        FoodSearchCandidate("alias", "全麦面包", listOf("燕麦吐司"), "GRAIN", false, 0, 0),
    )

    @Test
    fun `无关键词时收藏优先于常吃再按名称`() {
        assertEquals(
            listOf("favorite", "frequent", "alias", "plain", "prefix"),
            FoodSearchRules.filterAndSort(candidates, "", FoodFilter.ALL, null),
        )
    }

    @Test
    fun `搜索时收藏和常吃优先于普通前缀命中`() {
        val ids = FoodSearchRules.filterAndSort(candidates, "燕麦", FoodFilter.ALL, null)
        assertEquals(listOf("favorite", "alias", "prefix", "plain"), ids)
    }

    @Test
    fun `别名也可命中且仅返回相关类别`() {
        assertEquals(listOf("alias"), FoodSearchRules.filterAndSort(candidates, "吐司", FoodFilter.ALL, null))
        assertEquals(listOf("favorite", "alias", "plain"), FoodSearchRules.filterAndSort(candidates, "", FoodFilter.ALL, "GRAIN"))
    }

    @Test
    fun `常吃与收藏筛选互不混淆`() {
        assertEquals(listOf("frequent"), FoodSearchRules.filterAndSort(candidates, "", FoodFilter.FREQUENT, null))
        assertEquals(listOf("favorite"), FoodSearchRules.filterAndSort(candidates, "", FoodFilter.FAVORITE, null))
    }

    @Test
    fun `中文类别有可读名称`() {
        assertEquals("主食", FoodSearchRules.labelForCategory("GRAIN"))
        assertEquals("其他", FoodSearchRules.labelForCategory("UNKNOWN"))
    }
}
