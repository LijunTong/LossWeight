package com.joont.loseweight.domain.rules

/** AI 写入与备份校验共用的持久化边界，避免生成端可保存、备份端却拒收。 */
object StoredRecordLimits {
    const val MAX_FOOD_NAME = 200
    const val MAX_FOOD_CATEGORY = 100
    const val MAX_PORTION_LABEL = 100
    const val MAX_SOURCE = 2000
    const val MAX_SOURCE_VERSION = 100
    const val MAX_RECIPE_SOURCE_VERSION = 200
    const val MAX_NOTE = 2000

    val FOOD_KCAL_PER_100G = 0.0..2000.0
    val FOOD_MACRO_PER_100G = 0.0..1000.0
    val PORTION_GRAMS = 0.01..100_000.0
    val RECIPE_COMPONENT_GRAMS = 0.1..100_000.0
    val ENTRY_GRAMS = 0.0..100_000.0
    val ENTRY_KCAL = 0..100_000
    val ENTRY_MACRO_GRAMS = 0.0..10_000.0
    val EXERCISE_DURATION_MIN = 1..1440
    val EXERCISE_KCAL = 0..50_000
    val EXERCISE_MET = 0.0..50.0
    val WEIGHT_KG = 20.0..500.0
    val WATER_ML = 1..5000
    val DISH_SERVING_GRAMS = 1.0..2000.0
    val DISH_TOTAL_GRAMS = 1.0..100_000.0
    val DISH_COMPONENT_GRAMS = 1.0..2000.0

    fun isValidFoodName(name: String): Boolean = name.isNotBlank() && name.length <= MAX_FOOD_NAME

    fun isValidPortionLabel(label: String): Boolean = label.isNotBlank() && label.length <= MAX_PORTION_LABEL

    fun isValidStoredFoodNutrition(
        kcalPer100g: Double,
        proteinPer100g: Double,
        fatPer100g: Double,
        carbsPer100g: Double,
    ): Boolean = kcalPer100g.isFinite() && kcalPer100g in FOOD_KCAL_PER_100G &&
        listOf(proteinPer100g, fatPer100g, carbsPer100g).all { it.isFinite() && it in FOOD_MACRO_PER_100G }

    fun isValidEntryNutrition(
        kcal: Int,
        proteinG: Double,
        fatG: Double,
        carbsG: Double,
    ): Boolean = kcal in ENTRY_KCAL &&
        listOf(proteinG, fatG, carbsG).all { it.isFinite() && it in ENTRY_MACRO_GRAMS }
}
