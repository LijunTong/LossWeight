package com.joont.loseweight.domain.rules

import com.joont.loseweight.domain.model.MealType

data class MealFoodUsage(
    val foodId: String,
    val mealType: String,
    val loggedAtMillis: Long,
)

object MealSuggestionRules {
    private val CATEGORY_WEIGHTS: Map<MealType, Map<String, Int>> = mapOf(
        MealType.BREAKFAST to mapOf("DAIRY" to 2, "FRUIT" to 2, "GRAIN" to 2, "PROTEIN" to 1),
        MealType.LUNCH to mapOf("GRAIN" to 2, "PROTEIN" to 2, "VEGETABLE" to 2, "DISH" to 2, "CN_DISH" to 2, "WEST_DISH" to 2),
        MealType.DINNER to mapOf("PROTEIN" to 2, "VEGETABLE" to 2, "DISH" to 2, "CN_DISH" to 2, "WEST_DISH" to 2),
        MealType.SNACK to mapOf("FRUIT" to 2, "DAIRY" to 2, "SNACK" to 2),
    )

    private val KEYWORDS: Map<MealType, List<String>> = mapOf(
        MealType.BREAKFAST to listOf("鸡蛋", "蛋", "牛奶", "酸奶", "燕麦", "粥", "包子", "豆浆", "面包"),
        MealType.LUNCH to listOf("米饭", "面", "米粉", "肉", "炒", "鸡", "鱼", "虾"),
        MealType.DINNER to listOf("鱼", "虾", "鸡胸", "豆腐", "青菜", "蔬菜", "瘦肉"),
        MealType.SNACK to listOf("水果", "酸奶", "坚果", "苹果", "香蕉", "橙子"),
    )

    private val MEAL_PRIORITY = listOf(
        MealType.BREAKFAST, MealType.LUNCH, MealType.DINNER, MealType.SNACK,
    )

    private val MEAL_QUESTION = Regex(
        """(早餐|早饭|早上|午餐|午饭|中饭|中午|晚餐|晚饭|晚上|加餐|夜宵).{0,6}(?:吃什么|吃啥|吃点什么|吃点啥|吃些什么|吃哪些|怎么吃)""",
    )

    fun categoryBonus(meal: MealType, category: String): Int =
        CATEGORY_WEIGHTS[meal]?.get(category) ?: 0

    fun keywordOwner(name: String, aliases: List<String>, category: String): MealType? {
        val haystack = (listOf(name) + aliases).map { it.trim().lowercase() }
        val matches = mutableListOf<Pair<MealType, Int>>()
        KEYWORDS.forEach { (meal, words) ->
            words.forEach { word ->
                if (haystack.any { it.startsWith(word.lowercase()) }) {
                    matches += meal to word.length
                }
            }
        }
        if (matches.isEmpty()) return null
        val maxLength = matches.maxOf { it.second }
        val winners = matches.filter { it.second == maxLength }.map { it.first }.toSet()
        return if (winners.size == 1) winners.first() else MEAL_PRIORITY.first { it in winners }
    }

    fun keywordBonus(meal: MealType, name: String, aliases: List<String>, category: String): Int =
        if (keywordOwner(name, aliases, category) == meal) 3 else 0

    fun suggestionScore(meal: MealType, name: String, aliases: List<String>, category: String): Int =
        categoryBonus(meal, category) + keywordBonus(meal, name, aliases, category)

    /** 同餐次同分时，越靠前的常见词越优先；仅用于首屏推荐，不影响搜索命中。 */
    fun commonFoodRank(meal: MealType, name: String, aliases: List<String>, category: String): Int {
        if (keywordOwner(name, aliases, category) != meal) return 0
        val haystack = (listOf(name) + aliases).map { it.trim().lowercase() }
        val words = KEYWORDS[meal].orEmpty()
        val index = words.indexOfFirst { word -> haystack.any { it.startsWith(word.lowercase()) } }
        return if (index >= 0) words.size - index else 0
    }

    fun mealForHour(hour: Int): MealType = when (hour) {
        in 5..9 -> MealType.BREAKFAST
        in 10..13 -> MealType.LUNCH
        in 14..16 -> MealType.SNACK
        else -> MealType.DINNER
    }

    fun questionMeal(text: String): MealType? {
        val meal = MEAL_QUESTION.find(text.trim())?.groupValues?.get(1) ?: return null
        return when (meal) {
            "早餐", "早饭", "早上" -> MealType.BREAKFAST
            "午餐", "午饭", "中饭", "中午" -> MealType.LUNCH
            "晚餐", "晚饭", "晚上" -> MealType.DINNER
            else -> MealType.SNACK
        }
    }

    fun frequentForMeal(
        entries: List<MealFoodUsage>,
        meal: MealType,
        limit: Int = 6,
    ): List<String> = entries
        .filter { it.mealType == meal.name }
        .groupBy { it.foodId }
        .toList()
        .sortedWith(
            compareByDescending<Pair<String, List<MealFoodUsage>>> { it.second.size }
                .thenByDescending { it.second.maxOf { usage -> usage.loggedAtMillis } }
                .thenBy { it.first }
        )
        .take(limit)
        .map { it.first }
}
