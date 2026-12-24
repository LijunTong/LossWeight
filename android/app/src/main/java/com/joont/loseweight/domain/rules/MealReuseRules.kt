package com.joont.loseweight.domain.rules

data class MealReuseEntry(
    val epochDay: Long,
    val mealType: String,
    val foodId: String?,
    val grams: Double,
    val portionLabel: String?,
    val loggedAtMillis: Long,
)

data class MealReuseItem(
    val foodId: String,
    val grams: Double,
    val portionLabel: String?,
)

data class MealReuseSelection(
    val mealType: String,
    val items: List<MealReuseItem>,
)

/** 复用最近一餐或昨日最后一餐：只取出原菜名对应的食物、克数和份量标签，不自动入账。 */
object MealReuseRules {
    fun latestMeal(entries: List<MealReuseEntry>): MealReuseSelection? {
        val usable = entries.filter { it.foodId != null && it.grams in 1.0..2000.0 && it.loggedAtMillis > 0 }
        val latest = usable.maxByOrNull { it.loggedAtMillis } ?: return null
        return selectionFor(usable, latest.epochDay, latest.mealType)
    }

    fun latestMealOnDay(entries: List<MealReuseEntry>, epochDay: Long): MealReuseSelection? {
        val usable = entries.filter {
            it.epochDay == epochDay && it.foodId != null && it.grams in 1.0..2000.0 && it.loggedAtMillis > 0
        }
        val latest = usable.maxByOrNull { it.loggedAtMillis } ?: return null
        return selectionFor(usable, latest.epochDay, latest.mealType)
    }

    private fun selectionFor(entries: List<MealReuseEntry>, epochDay: Long, mealType: String): MealReuseSelection? {
        val items = entries
            .filter { it.epochDay == epochDay && it.mealType == mealType }
            .sortedBy { it.loggedAtMillis }
            .map { MealReuseItem(it.foodId!!, it.grams, it.portionLabel?.takeIf(String::isNotBlank)) }
            .distinctBy { it.foodId }
        return items.takeIf { it.isNotEmpty() }?.let { MealReuseSelection(mealType, it) }
    }
}
