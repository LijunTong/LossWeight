package com.joont.loseweight.domain.review

import com.joont.loseweight.domain.model.MealType
import com.joont.loseweight.domain.rules.WeightReading
import java.time.LocalDate

enum class RuleCode {
    UNDERWEIGHT,
    TOO_EARLY,
    INSUFFICIENT_DATA,
    ON_TRACK,
    TOO_FAST,
    PLATEAU_WATCH,
    PLATEAU_CONFIRMED,
    PROTEIN_FIRST,
    INCREASE_ACTIVITY,
    NEEDS_PROFESSIONAL,
}

data class ReviewMealLog(
    val epochDay: Long,
    val mealType: MealType,
    val kcal: Int,
    val proteinG: Double,
)

data class ReviewExerciseLog(
    val epochDay: Long,
    val durationMin: Int,
)

data class ReviewInput(
    val evaluationDate: LocalDate,
    val planStartDate: LocalDate,
    val currentTargetKcal: Int,
    val currentProteinTargetG: Int,
    val floorKcal: Int,
    val mealLogs: List<ReviewMealLog>,
    val weightReadings: List<WeightReading>,
    val exerciseLogs: List<ReviewExerciseLog> = emptyList(),
    /** 上一次评估是否已提示体重下降偏快。 */
    val previousTooFast: Boolean = false,
    /** 上一次评估是否已进入平台期观察。 */
    val plateauWatchActive: Boolean = false,
    /** 当前 BMI 低于 18.5：只给暂停与转介建议，不生成调整方案。 */
    val bmiUnderweight: Boolean = false,
)

data class ReviewEvidence(
    val effectiveDietDays: Int,
    val proteinTargetDays: Int,
    val recentWeightReadings: Int,
    val priorWeightReadings: Int,
    val averageKcal: Int?,
    val averageProteinG: Double?,
    val exerciseSessions: Int,
    val exerciseMinutes: Int,
    val weeklyChangePercent: Double?,
    val weeklyChangeKg: Double? = null,
    val recentAverageWeightKg: Double? = null,
    val priorAverageWeightKg: Double? = null,
    val requiredProteinTargetDays: Int = 0,
)

data class AdjustmentProposal(
    val newTargetKcal: Int,
    val deltaKcal: Int,
    val alternativeActivity: String? = null,
    val explanation: String,
)

data class ReviewAdvice(
    val code: RuleCode,
    val title: String,
    val detail: String,
    val evidence: ReviewEvidence,
    val proposal: AdjustmentProposal? = null,
)

data class WeeklyBehaviorSummary(
    val windowStartEpochDay: Long,
    val windowEndEpochDay: Long,
    val averageWeightKg: Double?,
    val weightChangeKg: Double?,
    val effectiveDietDays: Int,
    val trackedDays: Int,
    val averageKcal: Int?,
    val proteinTargetDays: Int,
    val exerciseSessions: Int,
    val exerciseMinutes: Int,
)
