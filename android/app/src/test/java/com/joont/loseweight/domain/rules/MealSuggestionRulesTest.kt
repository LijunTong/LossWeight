package com.joont.loseweight.domain.rules

import com.joont.loseweight.domain.model.MealType.BREAKFAST
import com.joont.loseweight.domain.model.MealType.DINNER
import com.joont.loseweight.domain.model.MealType.LUNCH
import com.joont.loseweight.domain.model.MealType.SNACK
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MealSuggestionRulesTest {

    @Test
    fun `类别权重按餐次表取值未列类别为零`() {
        assertEquals(2, MealSuggestionRules.categoryBonus(BREAKFAST, "DAIRY"))
        assertEquals(2, MealSuggestionRules.categoryBonus(BREAKFAST, "FRUIT"))
        assertEquals(2, MealSuggestionRules.categoryBonus(BREAKFAST, "GRAIN"))
        assertEquals(1, MealSuggestionRules.categoryBonus(BREAKFAST, "PROTEIN"))
        assertEquals(0, MealSuggestionRules.categoryBonus(BREAKFAST, "BEVERAGE"))

        assertEquals(2, MealSuggestionRules.categoryBonus(LUNCH, "GRAIN"))
        assertEquals(2, MealSuggestionRules.categoryBonus(LUNCH, "PROTEIN"))
        assertEquals(2, MealSuggestionRules.categoryBonus(LUNCH, "VEGETABLE"))
        assertEquals(2, MealSuggestionRules.categoryBonus(LUNCH, "DISH"))
        assertEquals(0, MealSuggestionRules.categoryBonus(LUNCH, "DAIRY"))

        assertEquals(2, MealSuggestionRules.categoryBonus(DINNER, "PROTEIN"))
        assertEquals(2, MealSuggestionRules.categoryBonus(DINNER, "VEGETABLE"))
        assertEquals(2, MealSuggestionRules.categoryBonus(DINNER, "DISH"))
        assertEquals(0, MealSuggestionRules.categoryBonus(DINNER, "GRAIN"))

        assertEquals(2, MealSuggestionRules.categoryBonus(SNACK, "FRUIT"))
        assertEquals(2, MealSuggestionRules.categoryBonus(SNACK, "DAIRY"))
        assertEquals(2, MealSuggestionRules.categoryBonus(SNACK, "SNACK"))
        assertEquals(0, MealSuggestionRules.categoryBonus(SNACK, "GRAIN"))

        assertEquals(0, MealSuggestionRules.categoryBonus(BREAKFAST, "OTHER"))
    }

    @Test
    fun `关键词归属长词胜出且同长早餐优先`() {
        assertEquals(BREAKFAST, MealSuggestionRules.keywordOwner("面包", emptyList(), "GRAIN"))
        assertEquals(BREAKFAST, MealSuggestionRules.keywordOwner("鸡蛋", emptyList(), "PROTEIN"))
        assertEquals(DINNER, MealSuggestionRules.keywordOwner("鸡胸肉", emptyList(), "PROTEIN"))
        assertEquals(BREAKFAST, MealSuggestionRules.keywordOwner("酸奶", emptyList(), "DAIRY"))
        assertNull(MealSuggestionRules.keywordOwner("白开水", emptyList(), "BEVERAGE"))
    }

    @Test
    fun `餐次得分等于类别分加关键词分且只在归属餐次给关键词分`() {
        assertEquals(5, MealSuggestionRules.suggestionScore(BREAKFAST, "牛奶", emptyList(), "DAIRY"))
        assertEquals(0, MealSuggestionRules.suggestionScore(LUNCH, "牛奶", emptyList(), "DAIRY"))
        assertEquals(3, MealSuggestionRules.keywordBonus(BREAKFAST, "牛奶", emptyList(), "DAIRY"))
        assertEquals(0, MealSuggestionRules.keywordBonus(LUNCH, "牛奶", emptyList(), "DAIRY"))
    }

    @Test
    fun `常见词排行在同分时优先牛奶而不是靠字母序`() {
        assertEquals(5, MealSuggestionRules.suggestionScore(BREAKFAST, "牛奶", emptyList(), "DAIRY"))
        assertEquals(5, MealSuggestionRules.suggestionScore(BREAKFAST, "酸奶", emptyList(), "DAIRY"))
        assertTrue(
            MealSuggestionRules.commonFoodRank(BREAKFAST, "牛奶", emptyList(), "DAIRY") >
                MealSuggestionRules.commonFoodRank(BREAKFAST, "酸奶", emptyList(), "DAIRY"),
        )
        assertEquals(0, MealSuggestionRules.commonFoodRank(LUNCH, "牛奶", emptyList(), "DAIRY"))
    }

    @Test
    fun `按本地小时推断默认餐次含深夜归晚餐`() {
        assertEquals(DINNER, MealSuggestionRules.mealForHour(0))
        assertEquals(DINNER, MealSuggestionRules.mealForHour(4))
        assertEquals(BREAKFAST, MealSuggestionRules.mealForHour(5))
        assertEquals(BREAKFAST, MealSuggestionRules.mealForHour(9))
        assertEquals(LUNCH, MealSuggestionRules.mealForHour(10))
        assertEquals(LUNCH, MealSuggestionRules.mealForHour(13))
        assertEquals(SNACK, MealSuggestionRules.mealForHour(14))
        assertEquals(SNACK, MealSuggestionRules.mealForHour(16))
        assertEquals(DINNER, MealSuggestionRules.mealForHour(17))
        assertEquals(DINNER, MealSuggestionRules.mealForHour(21))
        assertEquals(DINNER, MealSuggestionRules.mealForHour(22))
        assertEquals(DINNER, MealSuggestionRules.mealForHour(23))
    }

    @Test
    fun `从具体餐次问题识别早餐午餐晚餐和加餐`() {
        assertEquals(BREAKFAST, MealSuggestionRules.questionMeal("早餐吃什么"))
        assertEquals(BREAKFAST, MealSuggestionRules.questionMeal("早上吃点什么好？"))
        assertEquals(LUNCH, MealSuggestionRules.questionMeal("午餐吃什么"))
        assertEquals(LUNCH, MealSuggestionRules.questionMeal("午饭怎么吃更合适"))
        assertEquals(DINNER, MealSuggestionRules.questionMeal("晚餐吃什么"))
        assertEquals(DINNER, MealSuggestionRules.questionMeal("晚上吃什么比较好"))
        assertEquals(SNACK, MealSuggestionRules.questionMeal("加餐吃什么"))
        assertNull(MealSuggestionRules.questionMeal("下一餐怎么吃"))
        assertNull(MealSuggestionRules.questionMeal("我今天还能吃多少？下一餐怎么安排更合适？"))
        assertNull(MealSuggestionRules.questionMeal("早餐吃了一个鸡蛋"))
        assertNull(MealSuggestionRules.questionMeal("不吃早餐有什么影响"))
    }

    @Test
    fun `常吃按餐次历史统计并计次排序与截断`() {
        val entries = listOf(
            MealFoodUsage("a", "BREAKFAST", 100),
            MealFoodUsage("b", "BREAKFAST", 200),
            MealFoodUsage("b", "BREAKFAST", 300),
            MealFoodUsage("c", "BREAKFAST", 50),
            MealFoodUsage("d", "LUNCH", 999),
            MealFoodUsage("s", "SNACK", 400),
        )
        assertEquals(listOf("b", "a", "c"), MealSuggestionRules.frequentForMeal(entries, BREAKFAST))
        assertEquals(listOf("b", "a"), MealSuggestionRules.frequentForMeal(entries, BREAKFAST, 2))
        assertEquals(listOf("s"), MealSuggestionRules.frequentForMeal(entries, SNACK))
        assertEquals(emptyList<String>(), MealSuggestionRules.frequentForMeal(entries, DINNER))
    }
}
