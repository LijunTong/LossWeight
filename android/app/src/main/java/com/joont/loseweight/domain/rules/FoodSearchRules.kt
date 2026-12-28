package com.joont.loseweight.domain.rules

import com.joont.loseweight.domain.model.MealType

enum class FoodFilter { ALL, FREQUENT, FAVORITE }

data class FoodSearchCandidate(
    val id: String,
    val name: String,
    val aliases: List<String>,
    val category: String,
    val isFavorite: Boolean,
    val usageCount: Int,
    val lastUsedMillis: Long,
)

/** 食物库筛选与排序，纯 Kotlin 实现，供选择弹窗统一使用。 */
object FoodSearchRules {
    val categoryLabels: List<Pair<String, String>> = listOf(
        "CN_DISH" to "中餐菜品（AI估算）",
        "WEST_DISH" to "西餐菜品（估算）",
        "FRUIT" to "水果",
        "SNACK" to "零食",
        "BEVERAGE" to "饮料",
        "DISH" to "我的菜品",
        "OTHER" to "自定义",
    )

    fun labelForCategory(category: String): String = categoryLabels.firstOrNull { it.first == category }?.second ?: "其他"

    /** 首屏筛选入口只显示当前类别，避免五个类别常驻占满页面。 */
    fun categoryButtonLabel(category: String?): String = when (category) {
        null -> "全部类别"
        "CN_DISH" -> "中餐"
        "WEST_DISH" -> "西餐"
        "FRUIT" -> "水果"
        "SNACK" -> "零食"
        "BEVERAGE" -> "饮料"
        "DISH" -> "我的菜品"
        "OTHER" -> "自定义"
        else -> labelForCategory(category)
    }

    /** 没有个人记录时只说明通用排序，不暗示结果来自用户的常吃或收藏。 */
    fun sortExplanation(usesPersonalRanking: Boolean): String = if (usesPersonalRanking) {
        "排序：收藏、常吃优先，再看餐次常见程度"
    } else {
        "排序：暂按餐次常见程度；收藏或记过后会优先"
    }

    fun filterAndSort(
        candidates: List<FoodSearchCandidate>,
        query: String,
        filter: FoodFilter,
        category: String?,
        meal: MealType? = null,
    ): List<String> {
        val needle = query.trim().lowercase()
        return candidates.asSequence()
            .filter { candidate ->
                when (filter) {
                    FoodFilter.ALL -> true
                    FoodFilter.FREQUENT -> candidate.usageCount > 0
                    FoodFilter.FAVORITE -> candidate.isFavorite
                }
            }
            .filter { candidate -> category == null || candidate.category == category }
            .filter { candidate ->
                needle.isEmpty() || matchRank(candidate, needle) > 0
            }
            .sortedWith(
                compareByDescending<FoodSearchCandidate> { if (it.isFavorite) 2 else if (it.usageCount > 0) 1 else 0 }
                    .thenByDescending { it.usageCount }
                    .thenByDescending { it.lastUsedMillis }
                    .thenByDescending { if (needle.isEmpty() && it.category in setOf("CN_DISH", "WEST_DISH")) 1 else 0 }
                    .thenByDescending { if (meal == null) 0 else MealSuggestionRules.suggestionScore(meal, it.name, it.aliases, it.category) }
                    .thenByDescending { if (meal == null) 0 else MealSuggestionRules.commonFoodRank(meal, it.name, it.aliases, it.category) }
                    .thenByDescending { if (needle.isEmpty()) 0 else matchRank(it, needle) }
                    .thenBy { it.name.lowercase() }
                    .thenBy { it.id },
            )
            .map { it.id }
            .toList()
    }

    /** 2 = 名称/别名前缀命中，1 = 包含命中，0 = 不匹配。 */
    internal fun matchRank(candidate: FoodSearchCandidate, needle: String): Int {
        val name = candidate.name.lowercase()
        val aliases = candidate.aliases.map { it.trim().lowercase() }
        return when {
            name.startsWith(needle) || aliases.any { it.startsWith(needle) } -> 2
            name.contains(needle) || aliases.any { it.contains(needle) } -> 1
            else -> 0
        }
    }
}
