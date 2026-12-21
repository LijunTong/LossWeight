package com.joont.loseweight.domain.review

import com.joont.loseweight.domain.model.MealType
import java.time.LocalDate
import kotlin.math.ceil

data class NutritionAssessmentMealLog(
    val epochDay: Long,
    val mealType: MealType,
    val kcal: Int,
    val proteinG: Double,
    val fatG: Double,
    val carbsG: Double,
)

data class NutritionAssessmentInput(
    val evaluationDate: LocalDate,
    val planStartDate: LocalDate? = null,
    val targetKcal: Int,
    val targetProteinG: Int,
    val targetFatG: Int,
    val targetCarbsG: Int,
    val mealLogs: List<NutritionAssessmentMealLog>,
)

data class NutritionAssessment(
    val effectiveDietDays: Int,
    val dataSufficient: Boolean,
    val averageKcal: Double?,
    val averageProteinG: Double?,
    val averageFatG: Double?,
    val averageCarbsG: Double?,
    val calorieDeltaKcal: Double?,
    val proteinDeltaG: Double?,
    val fatDeltaG: Double?,
    val carbsDeltaG: Double?,
    val proteinTargetDays: Int?,
    val requiredProteinTargetDays: Int?,
)

object NutritionAssessmentEvaluator {
    fun assess(input: NutritionAssessmentInput): NutritionAssessment {
        val end = input.evaluationDate.toEpochDay()
        val windowStart = end - WeeklyReviewEvaluator.WINDOW_DAYS + 1
        val start = input.planStartDate?.toEpochDay()?.let { maxOf(windowStart, it) } ?: windowStart
        val byDay = input.mealLogs
            .filter { it.epochDay in start..end }
            .groupBy { it.epochDay }
        val effectiveDays = byDay.values.filter { logs ->
            WeeklyReviewEvaluator.isEffectiveDietDay(
                logs.map { ReviewMealLog(it.epochDay, it.mealType, it.kcal, it.proteinG) },
                input.targetKcal,
            )
        }
        val sufficient = effectiveDays.size >= WeeklyReviewEvaluator.MIN_EFFECTIVE_DIET_DAYS
        if (!sufficient) {
            return NutritionAssessment(
                effectiveDietDays = effectiveDays.size,
                dataSufficient = false,
                averageKcal = null,
                averageProteinG = null,
                averageFatG = null,
                averageCarbsG = null,
                calorieDeltaKcal = null,
                proteinDeltaG = null,
                fatDeltaG = null,
                carbsDeltaG = null,
                proteinTargetDays = null,
                requiredProteinTargetDays = null,
            )
        }
        val effectiveLogs = effectiveDays.flatten()
        val dayCount = effectiveDays.size
        val avgKcal = effectiveLogs.sumOf { it.kcal }.toDouble() / dayCount
        val avgProtein = effectiveLogs.sumOf { it.proteinG } / dayCount
        val avgFat = effectiveLogs.sumOf { it.fatG } / dayCount
        val avgCarbs = effectiveLogs.sumOf { it.carbsG } / dayCount
        val proteinTargetDays = effectiveDays.count { dayLogs ->
            dayLogs.sumOf { it.proteinG } >= input.targetProteinG * WeeklyReviewEvaluator.EFFECTIVE_PROTEIN_RATIO
        }
        return NutritionAssessment(
            effectiveDietDays = dayCount,
            dataSufficient = true,
            averageKcal = avgKcal,
            averageProteinG = avgProtein,
            averageFatG = avgFat,
            averageCarbsG = avgCarbs,
            calorieDeltaKcal = avgKcal - input.targetKcal,
            proteinDeltaG = avgProtein - input.targetProteinG,
            fatDeltaG = avgFat - input.targetFatG,
            carbsDeltaG = avgCarbs - input.targetCarbsG,
            proteinTargetDays = proteinTargetDays,
            requiredProteinTargetDays = ceil(dayCount * WeeklyReviewEvaluator.PROTEIN_TARGET_DAY_RATIO).toInt(),
        )
    }
}
