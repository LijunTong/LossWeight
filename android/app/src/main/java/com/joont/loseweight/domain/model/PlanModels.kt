package com.joont.loseweight.domain.model

import java.time.LocalDate

@JvmInline
value class EntryId(val value: String)

enum class MealType(val label: String) {
    BREAKFAST("早餐"),
    LUNCH("午餐"),
    DINNER("晚餐"),
    SNACK("加餐"),
    ;

    companion object {
        fun fromAiValue(value: String?): MealType? {
            val normalized = value?.trim()?.lowercase().orEmpty()
            if (normalized.isBlank()) return null
            return when (normalized) {
                "breakfast", "早餐", "早饭", "早上" -> BREAKFAST
                "lunch", "午餐", "午饭", "中午", "noon" -> LUNCH
                "dinner", "supper", "晚餐", "晚饭", "晚上" -> DINNER
                "snack", "加餐", "零食", "点心", "夜宵" -> SNACK
                else -> entries.firstOrNull { it.name.equals(normalized, ignoreCase = true) || it.label == normalized }
            }
        }
    }
}

enum class PlanStatus { ACTIVE, SUPERSEDED, COMPLETED, PAUSED }

enum class Phase(val range: IntRange, val label: String) {
    ADAPT(1..2, "适应期"),
    STEADY(3..8, "稳走期"),
    CONSOLIDATE(9..12, "巩固期"),
}

enum class EnergySex(val label: String) {
    FEMALE("女"),
    MALE("男"),
    UNSPECIFIED("暂不提供"),
}

enum class ActivityLevel(val label: String, val description: String, val factor: Double) {
    SEDENTARY("久坐", "日常工作以坐着为主，很少运动", 1.2),
    LIGHT("轻度活动", "每周 1–3 次轻量运动或日常步行较多", 1.375),
    MODERATE("中度活动", "每周 3–5 次中等强度运动", 1.55),
    HIGH("高度活动", "每周 6–7 次运动或体力工作", 1.725),
    VERY_HIGH("极高活动", "高强度训练或重体力工作", 1.9),
}

data class PlanInput(
    val age: Int,
    val heightCm: Double,
    val weightKg: Double,
    val goalWeightKg: Double,
    val sex: EnergySex,
    val activity: ActivityLevel,
)

data class MacroTargets(
    val kcal: Int,
    val proteinG: Int,
    val fatG: Int,
    val carbsG: Int,
)

data class DailyTargets(
    val kcal: Int,
    val proteinG: Int,
    val fatG: Int,
    val carbsG: Int,
    val bmrKcal: Double,
    val tdeeKcal: Double,
    val deficitKcal: Double,
    val predictedWeeklyKg: Double,
    val predicted12WeekKg: Double,
    val formulaVersion: String,
    val isConservativeEstimate: Boolean = false,
)

enum class PlanRejectReason {
    SCREENING_REQUIRED,
    AGE_OUT_OF_RANGE,
    INVALID_BODY_METRICS,
    UNDERWEIGHT,
    GOAL_UNSAFE,
    INSUFFICIENT_DEFICIT,
    TARGET_BELOW_FLOOR,
    MACROS_INVALID,
}

sealed interface PlanOutcome {
    data class Eligible(val targets: DailyTargets) : PlanOutcome
    data class Rejected(val reason: PlanRejectReason, val message: String) : PlanOutcome
}

data class Plan(
    val id: String,
    val status: PlanStatus,
    val startEpochDay: Long,
    val effectiveFromEpochDay: Long,
    val durationWeeks: Int = 12,
    val targetKcal: Int,
    val proteinG: Int,
    val fatG: Int,
    val carbsG: Int,
    val bmrKcal: Double,
    val tdeeKcal: Double,
    val deficitKcal: Double,
    val goalWeightKg: Double,
    val formulaVersion: String,
    val parentPlanId: String?,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
) {
    fun startDate(): LocalDate = LocalDate.ofEpochDay(startEpochDay)
    fun effectiveFrom(): LocalDate = LocalDate.ofEpochDay(effectiveFromEpochDay)
}

fun Plan.toMacroTargets(): MacroTargets = MacroTargets(targetKcal, proteinG, fatG, carbsG)

enum class FoodCategory(val label: String) {
    GRAIN("主食谷薯"), PROTEIN("肉蛋豆奶"), VEGETABLE("蔬菜菌菇"), FRUIT("水果"),
    DAIRY("奶类"), SNACK("零食饮品"), BEVERAGE("饮品"), DISH("家常菜"), OTHER("其他"),
}

data class FoodPortion(
    val id: String,
    val label: String,
    val grams: Double,
    val sortOrder: Int,
    val isDefault: Boolean,
)

data class FoodItem(
    val id: String,
    val name: String,
    val aliases: List<String>,
    val category: FoodCategory,
    val kcalPer100g: Double,
    val proteinPer100g: Double,
    val fatPer100g: Double,
    val carbsPer100g: Double,
    val isBuiltin: Boolean,
    val isArchived: Boolean = false,
    val source: String? = null,
    val sourceVersion: String? = null,
    val portions: List<FoodPortion> = emptyList(),
    val createdAtMillis: Long = 0,
    val updatedAtMillis: Long = 0,
)

data class NutritionSnapshot(
    val kcal: Int,
    val proteinG: Double,
    val fatG: Double,
    val carbsG: Double,
)

data class FoodEntry(
    val id: String,
    val loggedEpochDay: Long,
    val mealType: MealType,
    val foodId: String?,
    val nameSnapshot: String,
    val grams: Double,
    val kcal: Int,
    val proteinG: Double,
    val fatG: Double,
    val carbsG: Double,
    val portionLabel: String?,
    val note: String?,
    val loggedAtMillis: Long,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
)

data class WeightEntry(
    val id: String,
    val epochDay: Long,
    val weightKg: Double,
    val measuredAtMillis: Long,
    val note: String?,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
)

data class WaistEntry(
    val id: String,
    val epochDay: Long,
    val waistCm: Double,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
)

data class WaterEntry(
    val id: String,
    val epochDay: Long,
    val amountMl: Int,
    val loggedAtMillis: Long,
)

enum class ExerciseIntensity(val label: String) { LOW("低"), MODERATE("中"), HIGH("高") }

data class ExerciseType(
    val id: String,
    val name: String,
    val met: Double,
    val isStrength: Boolean = false,
    val category: String = "",
)

data class ExerciseEntry(
    val id: String,
    val loggedEpochDay: Long,
    val exerciseTypeId: String?,
    val nameSnapshot: String,
    val durationMin: Int,
    val intensity: ExerciseIntensity,
    val met: Double,
    val weightSnapshotKg: Double,
    val kcalEstimated: Int,
    val isStrength: Boolean,
    val note: String?,
    val loggedAtMillis: Long,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
)

data class DailySteps(
    val epochDay: Long,
    val steps: Int,
    val source: String,
    val updatedAtMillis: Long,
)

data class UserProfile(
    val age: Int,
    val heightCm: Double,
    val sexForEnergy: EnergySex,
    val activityLevel: ActivityLevel,
    val startWeightKg: Double,
    val currentGoalWeightKg: Double,
    val updatedAtMillis: Long,
)

data class DaySummary(
    val kcal: Int,
    val proteinG: Double,
    val fatG: Double,
    val carbsG: Double,
    val waterMl: Int,
    val entryCount: Int,
)
