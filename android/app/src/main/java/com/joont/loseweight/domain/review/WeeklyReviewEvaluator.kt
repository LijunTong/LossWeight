package com.joont.loseweight.domain.review

import com.joont.loseweight.domain.model.MealType
import com.joont.loseweight.domain.rules.WeightTrendCalculator
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.ceil

/**
 * 回顾只读取日志并产生建议；修改预算必须由用户明确接受后走 [PlanAdjustmentPolicy]。
 * 所有阈值集中在常量中，与 docs/开发文档.md 的 review-v1 对应。
 */
object WeeklyReviewEvaluator {
    const val REVIEW_RULE_VERSION = "review-v1"
    const val EFFECTIVE_PROTEIN_RATIO = 0.80
    const val EFFECTIVE_DIET_RATIO = 0.60
    const val EFFECTIVE_MAIN_MEALS = 2
    const val MIN_EFFECTIVE_DIET_DAYS = 7
    const val PROTEIN_TARGET_DAY_RATIO = 0.60
    const val MIN_WEIGHT_READINGS_EACH_WINDOW = 3
    const val FAST_LOSS_PERCENT = -1.0
    const val PLATEAU_PERCENT = -0.2
    const val STEP_KCAL = 100
    const val ACTIVITY_ALTERNATIVE_MINUTES = 150
    const val WINDOW_DAYS = 14L
    const val INSUFFICIENT_DATA_RETRY_DAYS = 3L

    fun evaluate(input: ReviewInput): ReviewAdvice {
        val evidence = evidence(input)
        if (input.bmiUnderweight) {
            return ReviewAdvice(
                RuleCode.UNDERWEIGHT,
                "先暂停减脂，照顾好身体",
                "当前 BMI 已低于 18.5。建议先维持体重，并咨询医生或注册营养师；你仍可以继续记录饮食、体重和感受。",
                evidence,
            )
        }
        if (planDaysCompleted(input.planStartDate, input.evaluationDate) < WINDOW_DAYS) {
            return ReviewAdvice(
                RuleCode.TOO_EARLY,
                "计划满 14 天后再评估",
                "先按现在的节奏记录，不用急着调整。",
                evidence,
            )
        }
        if (evidence.effectiveDietDays < MIN_EFFECTIVE_DIET_DAYS ||
            evidence.recentWeightReadings < MIN_WEIGHT_READINGS_EACH_WINDOW ||
            evidence.priorWeightReadings < MIN_WEIGHT_READINGS_EACH_WINDOW ||
            evidence.weeklyChangePercent == null
        ) {
            return ReviewAdvice(
                RuleCode.INSUFFICIENT_DATA,
                "记录还不完整",
                "有效饮食日或称重次数不足，本期先不下结论、不改目标。",
                evidence,
            )
        }
        val changePercent = evidence.weeklyChangePercent
        if (changePercent < FAST_LOSS_PERCENT) {
            if (!input.previousTooFast) {
                return ReviewAdvice(
                    RuleCode.TOO_FAST,
                    "下降偏快，先稳住",
                    "最近 7 天降幅超过体重的 1%。先确认是否漏记饮食或身体不适；下一次仍偏快，再考虑温和调高预算。",
                    evidence,
                )
            }
            val newTarget = input.currentTargetKcal + STEP_KCAL
            return ReviewAdvice(
                RuleCode.TOO_FAST,
                "每日预算可加回 100 千卡",
                "连续两次下降偏快，可把每日预算调到 $newTarget 千卡；是否采纳由你决定，运动消耗仍不加回摄入。",
                evidence,
                AdjustmentProposal(
                    newTargetKcal = newTarget,
                    deltaKcal = STEP_KCAL,
                    explanation = "连续两次周降幅超过周体重的 1%，为防止掉得过快伤害身体，预算上调 100 千卡。",
                ),
            )
        }
        if (changePercent >= PLATEAU_PERCENT) {
            if (!input.plateauWatchActive) {
                return ReviewAdvice(
                    RuleCode.PLATEAU_WATCH,
                    "先观察一周",
                    "单周持平很常见；多走一点、睡好一点，下一期再确认。",
                    evidence,
                )
            }
            if (evidence.proteinTargetDays < evidence.requiredProteinTargetDays) {
                return ReviewAdvice(
                    RuleCode.PROTEIN_FIRST,
                    "先补足蛋白质",
                    "连续两周变化不大，蛋白质达标天数也偏少。三餐先安排足够的蛋、奶、豆制品、鱼禽肉。",
                    evidence,
                )
            }
            val lowered = input.currentTargetKcal - STEP_KCAL
            if (lowered >= input.floorKcal) {
                return ReviewAdvice(
                    RuleCode.PLATEAU_CONFIRMED,
                    "每日预算可下调 100 千卡",
                    "连续两周持平、记录完整且蛋白质达标。新预算为 $lowered 千卡，仍不低于安全下限；是否采纳由你决定。",
                    evidence,
                    AdjustmentProposal(
                        newTargetKcal = lowered,
                        deltaKcal = -STEP_KCAL,
                        explanation = "连续两周处于平台期（周均降幅不足 0.2%），且有效记录与蛋白质达标，预算小幅下调 100 千卡。",
                    ),
                )
            }
            if (evidence.exerciseMinutes < ACTIVITY_ALTERNATIVE_MINUTES) {
                return ReviewAdvice(
                    RuleCode.INCREASE_ACTIVITY,
                    "保持现有预算，增加日常活动",
                    "预算已到安全下限，不再往下减。每周可安排总计约 150 分钟快走或等效的中等强度活动；运动消耗不会加回摄入预算。",
                    evidence,
                    AdjustmentProposal(
                        newTargetKcal = input.currentTargetKcal,
                        deltaKcal = 0,
                        alternativeActivity = "每天约多走 1500 步，或每周 2 次、每次 20–30 分钟快走，循序渐进。",
                        explanation = "预算已到安全下限，不调整摄入，优先增加活动或改善蛋白质分配。",
                    ),
                )
            }
            return ReviewAdvice(
                RuleCode.NEEDS_PROFESSIONAL,
                "让专业人士一起看看",
                "连续两周持平，预算已到下限且活动量不低。建议带最近的饮食和体重记录咨询医生或注册营养师，不自行再减。",
                evidence,
            )
        }
        return ReviewAdvice(
            RuleCode.ON_TRACK,
            "节奏正好，不需要调整",
            "体重变化在温和范围内，继续按现在的节奏吃饭、记录和休息。",
            evidence,
        )
    }

    fun evidence(input: ReviewInput): ReviewEvidence {
        val end = input.evaluationDate.toEpochDay()
        val start = end - WINDOW_DAYS + 1
        val recentStart = end - 6
        val priorStart = end - 13
        val planStart = maxOf(start, input.planStartDate.toEpochDay())
        val logsInWindow = input.mealLogs.filter { it.epochDay in start..end }
        val byDay = logsInWindow.groupBy { it.epochDay }
        var effectiveDietDays = 0
        var proteinDays = 0
        var trackedFoodDays = 0
        for (day in planStart..end) {
            val dayLogs = byDay[day] ?: continue
            if (dayLogs.isNotEmpty()) trackedFoodDays++
            val mainMeals = dayLogs.asSequence().filter { it.mealType != MealType.SNACK }.map { it.mealType }.toSet().size
            val kcal = dayLogs.sumOf { it.kcal }
            val isEffective = mainMeals >= EFFECTIVE_MAIN_MEALS && kcal >= ceil(input.currentTargetKcal * EFFECTIVE_DIET_RATIO)
            if (isEffective) {
                effectiveDietDays++
                val protein = dayLogs.sumOf { it.proteinG }
                if (protein >= input.currentProteinTargetG * EFFECTIVE_PROTEIN_RATIO) proteinDays++
            }
        }
        val recentLogs = logsInWindow.filter { it.epochDay >= recentStart }
        val recentDaysWithMeals = recentLogs.map { it.epochDay }.distinct().size
        val avgKcal = if (recentDaysWithMeals > 0) recentLogs.sumOf { it.kcal } / recentDaysWithMeals else null
        val avgProtein = if (recentDaysWithMeals > 0) {
            NutritionFormatting.round1(recentLogs.groupBy { it.epochDay }.values.sumOf { it.sumOf { log -> log.proteinG } } / recentDaysWithMeals)
        } else null
        val trend = WeightTrendCalculator.trend(input.weightReadings, input.evaluationDate)
        val recentExercise = input.exerciseLogs.filter { it.epochDay in recentStart..end && it.durationMin > 0 }
        return ReviewEvidence(
            effectiveDietDays = effectiveDietDays,
            proteinTargetDays = proteinDays,
            recentWeightReadings = trend.recent.validReadings,
            priorWeightReadings = trend.prior.validReadings,
            averageKcal = avgKcal,
            averageProteinG = avgProtein,
            exerciseSessions = recentExercise.size,
            exerciseMinutes = recentExercise.sumOf { it.durationMin },
            weeklyChangePercent = trend.weeklyChangePercent,
            weeklyChangeKg = trend.weeklyChangeKg,
            recentAverageWeightKg = trend.recent.meanKg,
            priorAverageWeightKg = trend.prior.meanKg,
            requiredProteinTargetDays = ceil(effectiveDietDays * PROTEIN_TARGET_DAY_RATIO).toInt(),
        )
    }

    fun behaviorSummary(input: ReviewInput): WeeklyBehaviorSummary {
        val end = input.evaluationDate.toEpochDay()
        val start = end - 6
        val recentStart = end - 6
        val priorStart = end - 13
        val recentLogs = input.mealLogs.filter { it.epochDay in start..end }
        val byDay = recentLogs.groupBy { it.epochDay }
        var effectiveDays = 0
        var proteinDays = 0
        for (day in start..end) {
            val dayLogs = byDay[day] ?: continue
            val mainMeals = dayLogs.asSequence().filter { it.mealType != MealType.SNACK }.map { it.mealType }.toSet().size
            if (mainMeals >= EFFECTIVE_MAIN_MEALS && dayLogs.sumOf { it.kcal } >= ceil(input.currentTargetKcal * EFFECTIVE_DIET_RATIO)) {
                effectiveDays++
                if (dayLogs.sumOf { it.proteinG } >= input.currentProteinTargetG * EFFECTIVE_PROTEIN_RATIO) proteinDays++
            }
        }
        val trend = WeightTrendCalculator.trend(input.weightReadings, input.evaluationDate)
        val exercise = input.exerciseLogs.filter { it.epochDay in start..end && it.durationMin > 0 }
        val tracked = buildSet {
            recentLogs.forEach { add(it.epochDay) }
            input.weightReadings.forEach { if (it.epochDay in start..end) add(it.epochDay) }
            exercise.forEach { add(it.epochDay) }
        }.size
        val avgKcal = if (byDay.isNotEmpty()) recentLogs.sumOf { it.kcal } / byDay.size else null
        return WeeklyBehaviorSummary(
            windowStartEpochDay = start,
            windowEndEpochDay = end,
            averageWeightKg = trend.recent.meanKg,
            weightChangeKg = trend.weeklyChangeKg,
            effectiveDietDays = effectiveDays,
            trackedDays = tracked,
            averageKcal = avgKcal,
            proteinTargetDays = proteinDays,
            exerciseSessions = exercise.size,
            exerciseMinutes = exercise.sumOf { it.durationMin },
        )
    }

    fun planDaysCompleted(start: LocalDate, today: LocalDate): Long =
        maxOf(0L, ChronoUnit.DAYS.between(start, today))

    fun reviewCooldownDays(ruleCode: RuleCode): Long =
        if (ruleCode == RuleCode.INSUFFICIENT_DATA) INSUFFICIENT_DATA_RETRY_DAYS else WINDOW_DAYS

    fun nextReviewEligibleOn(evaluatedOn: LocalDate, ruleCode: RuleCode): LocalDate =
        evaluatedOn.plusDays(reviewCooldownDays(ruleCode))

    fun shouldOfferNextReview(planStart: LocalDate, today: LocalDate, lastCompletedReview: LocalDate?): Boolean {
        if (planDaysCompleted(planStart, today) < WINDOW_DAYS) return false
        if (lastCompletedReview == null) return true
        return ChronoUnit.DAYS.between(lastCompletedReview, today) >= WINDOW_DAYS
    }
}

private object NutritionFormatting {
    fun round1(value: Double): Double = kotlin.math.floor(value * 10.0 + 0.5 + 1e-9) / 10.0
}

/**
 * 调整预算只在这里按“用户接受”生成新计划值；原计划、目标下限与版本校验缺一不可。
 */
object PlanAdjustmentPolicy {
    const val ADJUSTMENT_RULE_VERSION = "adjust-v1"

    sealed interface Decision {
        data class Accepted(
            val effectiveFromEpochDay: Long,
            val newTargetKcal: Int,
            val newProteinG: Int,
            val newFatG: Int,
            val newCarbsG: Int,
            val reasonCode: RuleCode,
        ) : Decision
        data class Rejected(val reason: String) : Decision
    }

    fun accept(
        advice: ReviewAdvice,
        today: LocalDate,
        previousPlanTargetKcal: Int,
        floorKcal: Int,
        goalWeightKg: Double,
        bmiUnderweight: Boolean = false,
    ): Decision {
        if (bmiUnderweight) {
            return Decision.Rejected("当前 BMI 已低于 18.5，先暂停减脂调整，必要时请咨询医生或注册营养师。")
        }
        val proposal = advice.proposal ?: return Decision.Rejected("这一条只是观察建议，没有需要采用的预算调整。")
        if (advice.code != RuleCode.TOO_FAST && advice.code != RuleCode.PLATEAU_CONFIRMED) {
            return Decision.Rejected("当前建议不修改热量目标。")
        }
        val expected = if (advice.code == RuleCode.TOO_FAST) previousPlanTargetKcal + WeeklyReviewEvaluator.STEP_KCAL
        else previousPlanTargetKcal - WeeklyReviewEvaluator.STEP_KCAL
        if (proposal.newTargetKcal != expected) return Decision.Rejected("建议值与当前计划不一致，请重新回顾后再试。")
        if (proposal.newTargetKcal < floorKcal) return Decision.Rejected("新预算低于安全下限，不能采用。")
        val macros = com.joont.loseweight.domain.rules.MacroCalculator.forTarget(proposal.newTargetKcal, goalWeightKg)
            ?: return Decision.Rejected("新预算无法得出合适的宏量分配。")
        return Decision.Accepted(
            effectiveFromEpochDay = today.toEpochDay() + 1,
            newTargetKcal = proposal.newTargetKcal,
            newProteinG = macros.proteinG,
            newFatG = macros.fatG,
            newCarbsG = macros.carbsG,
            reasonCode = advice.code,
        )
    }
}
