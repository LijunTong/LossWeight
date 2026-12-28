package com.joont.loseweight.domain.rules

import com.joont.loseweight.domain.model.MealType.BREAKFAST
import com.joont.loseweight.domain.model.MealType.LUNCH
import com.joont.loseweight.domain.model.MealType.SNACK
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
        assertEquals("中餐菜品（AI估算）", FoodSearchRules.labelForCategory("CN_DISH"))
        assertEquals("西餐菜品（估算）", FoodSearchRules.labelForCategory("WEST_DISH"))
        assertEquals("水果", FoodSearchRules.labelForCategory("FRUIT"))
        assertEquals("零食", FoodSearchRules.labelForCategory("SNACK"))
        assertEquals("饮料", FoodSearchRules.labelForCategory("BEVERAGE"))
        assertEquals("我的菜品", FoodSearchRules.labelForCategory("DISH"))
        assertEquals("其他", FoodSearchRules.labelForCategory("UNKNOWN"))
        assertEquals("其他", FoodSearchRules.labelForCategory("GRAIN"))
    }

    @Test
    fun `首屏类别入口显示当前类别短名称`() {
        assertEquals("全部类别", FoodSearchRules.categoryButtonLabel(null))
        assertEquals("中餐", FoodSearchRules.categoryButtonLabel("CN_DISH"))
        assertEquals("西餐", FoodSearchRules.categoryButtonLabel("WEST_DISH"))
        assertEquals("水果", FoodSearchRules.categoryButtonLabel("FRUIT"))
        assertEquals("零食", FoodSearchRules.categoryButtonLabel("SNACK"))
        assertEquals("饮料", FoodSearchRules.categoryButtonLabel("BEVERAGE"))
        assertEquals("我的菜品", FoodSearchRules.categoryButtonLabel("DISH"))
        assertEquals("自定义", FoodSearchRules.categoryButtonLabel("OTHER"))
        assertEquals("其他", FoodSearchRules.categoryButtonLabel("GRAIN"))
    }

    @Test
    fun `排序说明在新用户与有个人记录时如实区分`() {
        val fresh = FoodSearchRules.sortExplanation(usesPersonalRanking = false)
        val personal = FoodSearchRules.sortExplanation(usesPersonalRanking = true)
        assertEquals("排序：暂按餐次常见程度；收藏或记过后会优先", fresh)
        assertEquals("排序：收藏、常吃优先，再看餐次常见程度", personal)
        assertEquals(true, fresh.contains("暂按"))
        assertEquals(false, fresh.contains("收藏、常吃优先"))
    }

    @Test
    fun `无餐次时排序行为保持不变`() {
        assertEquals(
            listOf("favorite", "frequent", "alias", "plain", "prefix"),
            FoodSearchRules.filterAndSort(candidates, "", FoodFilter.ALL, null, null),
        )
    }

    @Test
    fun `餐次加权让该餐常见类别排前且无关餐次恢复默认顺序`() {
        val three = listOf(
            FoodSearchCandidate("rice", "米饭", emptyList(), "GRAIN", false, 0, 0),
            FoodSearchCandidate("water", "白开水", emptyList(), "BEVERAGE", false, 0, 0),
            FoodSearchCandidate("misc", "杂项", emptyList(), "OTHER", false, 0, 0),
        )
        assertEquals(
            listOf("rice", "misc", "water"),
            FoodSearchRules.filterAndSort(three, "", FoodFilter.ALL, null, LUNCH),
        )
        assertEquals(
            listOf("misc", "water", "rice"),
            FoodSearchRules.filterAndSort(three, "", FoodFilter.ALL, null, SNACK),
        )
    }

    @Test
    fun `餐次分不压制收藏与常吃档位`() {
        val two = listOf(
            FoodSearchCandidate("fav", "收藏燕麦", emptyList(), "GRAIN", true, 1, 10),
            FoodSearchCandidate("rice", "米饭", emptyList(), "GRAIN", false, 0, 0),
        )
        assertEquals(
            listOf("fav", "rice"),
            FoodSearchRules.filterAndSort(two, "", FoodFilter.ALL, null, LUNCH),
        )
    }

    @Test
    fun `同无历史无收藏时关键词命中决定餐次内顺序`() {
        val two = listOf(
            FoodSearchCandidate("rice", "米饭", emptyList(), "GRAIN", false, 0, 0),
            FoodSearchCandidate("bread", "面包", emptyList(), "GRAIN", false, 0, 0),
        )
        assertEquals(
            listOf("bread", "rice"),
            FoodSearchRules.filterAndSort(two, "", FoodFilter.ALL, null, BREAKFAST),
        )
    }

    @Test
    fun `同餐次同分无历史时常见词排行优先于名称排序`() {
        val foods = listOf(
            FoodSearchCandidate("yogurt", "酸奶", emptyList(), "DAIRY", false, 0, 0),
            FoodSearchCandidate("milk", "牛奶", emptyList(), "DAIRY", false, 0, 0),
        )
        assertEquals(
            listOf("milk", "yogurt"),
            FoodSearchRules.filterAndSort(foods, "", FoodFilter.ALL, null, BREAKFAST),
        )
    }

    @Test
    fun `无关键词时中餐西餐菜品排在普通食材前且标注AI估算`() {
        val list = listOf(
            FoodSearchCandidate("rice", "米饭", emptyList(), "GRAIN", false, 0, 0),
            FoodSearchCandidate("dish", "番茄炒蛋", emptyList(), "CN_DISH", false, 0, 0),
            FoodSearchCandidate("fav", "收藏燕麦", emptyList(), "GRAIN", true, 0, 0),
        )
        assertEquals(listOf("fav", "dish", "rice"), FoodSearchRules.filterAndSort(list, "", FoodFilter.ALL, null))
        assertEquals(listOf("dish"), FoodSearchRules.filterAndSort(list, "", FoodFilter.ALL, "CN_DISH"))
        assertEquals("中餐菜品（AI估算）", FoodSearchRules.labelForCategory("CN_DISH"))
        assertEquals("西餐菜品（估算）", FoodSearchRules.labelForCategory("WEST_DISH"))
    }
}
