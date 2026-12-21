package com.joont.loseweight.domain.rules

import com.joont.loseweight.domain.model.DailyTargets
import com.joont.loseweight.domain.model.MacroTargets
import com.joont.loseweight.domain.model.PlanInput
import com.joont.loseweight.domain.model.PlanOutcome
import com.joont.loseweight.domain.model.PlanRejectReason
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object EnergyPlanCalculator {
    const val FORMULA_VERSION = "energy-v1"
    const val MIN_AGE = 18
    const val MAX_AGE = 64
    const val MIN_HEIGHT_CM = 120.0
    const val MAX_HEIGHT_CM = 230.0
    const val MIN_WEIGHT_KG = 35.0
    const val MAX_WEIGHT_KG = 300.0
    const val MIN_TARGET_BMI = 18.5
    const val MIN_DEFICIT_KCAL = 150.0
    const val KCAL_PER_KG_FAT = 7700.0
    const val PLAN_DAYS = 84
    private const val MIN_SANE_DEFICIT = 300.0
    private const val MAX_SANE_DEFICIT = 500.0

    fun evaluate(input: PlanInput, screeningPassed: Boolean = false): PlanOutcome {
        if (!screeningPassed) {
            return PlanOutcome.Rejected(
                PlanRejectReason.SCREENING_REQUIRED,
                "健康筛查尚未通过，请先完成筛查或使用仅记录模式。",
            )
        }
        if (input.age !in MIN_AGE..MAX_AGE) {
            return PlanOutcome.Rejected(
                PlanRejectReason.AGE_OUT_OF_RANGE,
                "目前只为 18–64 岁成年人估算日常预算；其他年龄请咨询专业人士。",
            )
        }
        if (!input.heightCm.isFinite() || input.heightCm !in MIN_HEIGHT_CM..MAX_HEIGHT_CM ||
            !input.weightKg.isFinite() || input.weightKg !in MIN_WEIGHT_KG..MAX_WEIGHT_KG
        ) {
            return PlanOutcome.Rejected(
                PlanRejectReason.INVALID_BODY_METRICS,
                "请检查身高和体重是否在可估算范围内。",
            )
        }
        if (WeightTrendCalculator.isUnderweight(WeightTrendCalculator.bmi(input.weightKg, input.heightCm))) {
            return PlanOutcome.Rejected(
                PlanRejectReason.UNDERWEIGHT,
                "当前 BMI 已低于 18.5。建议先暂停减脂，维持体重，并咨询医生或注册营养师。",
            )
        }
        val safeMinimumGoal = maxOf(
            MIN_TARGET_BMI * (input.heightCm / 100.0) * (input.heightCm / 100.0),
            input.weightKg - 6.0,
            input.weightKg * 0.90,
        )
        if (!input.goalWeightKg.isFinite() || input.goalWeightKg >= input.weightKg ||
            input.goalWeightKg < safeMinimumGoal
        ) {
            return PlanOutcome.Rejected(
                PlanRejectReason.GOAL_UNSAFE,
                "这个目标低于 12 周的安全范围，建议先把目标定在 ${formatOneDecimal(safeMinimumGoal)} kg 或以上。",
            )
        }
        val bmr = bmr(input)
        val tdee = bmr * input.activity.factor
        val defaultDeficit = (tdee * 0.15).coerceIn(MIN_SANE_DEFICIT, MAX_SANE_DEFICIT)
        val maxWeeklyLoss = min(0.5, 0.01 * input.weightKg)
        val maxDeficit = maxWeeklyLoss * KCAL_PER_KG_FAT / 7.0
        val deficit = min(defaultDeficit, maxDeficit)
        val floorKcal = if (input.sex == com.joont.loseweight.domain.model.EnergySex.MALE) 1500 else 1200
        val rawTarget = tdee - deficit
        val targetKcal = max(floorKcal, roundTo10(rawTarget))
        if (targetKcal < floorKcal) {
            return PlanOutcome.Rejected(
                PlanRejectReason.TARGET_BELOW_FLOOR,
                "估算目标低于安全下限，暂不建议制造热量缺口。",
            )
        }
        val deficitActual = tdee - targetKcal
        if (deficitActual < MIN_DEFICIT_KCAL) {
            return PlanOutcome.Rejected(
                PlanRejectReason.INSUFFICIENT_DEFICIT,
                "安全范围内的热量缺口不足 150 kcal，建议先提高日常活动，或咨询营养专业人士。",
            )
        }
        val macros = MacroCalculator.forTarget(targetKcal, input.goalWeightKg)
        if (macros == null || macros.carbsG < 0 || macros.proteinG < 0 || macros.fatG < 0) {
            return PlanOutcome.Rejected(
                PlanRejectReason.MACROS_INVALID,
                "按当前目标估算的宏量分配不合适，请咨询专业人士。",
            )
        }
        return PlanOutcome.Eligible(
            DailyTargets(
                kcal = targetKcal,
                proteinG = macros.proteinG,
                fatG = macros.fatG,
                carbsG = macros.carbsG,
                bmrKcal = bmr,
                tdeeKcal = tdee,
                deficitKcal = deficitActual,
                predictedWeeklyKg = deficitActual * 7.0 / KCAL_PER_KG_FAT,
                predicted12WeekKg = deficitActual * PLAN_DAYS / KCAL_PER_KG_FAT,
                formulaVersion = FORMULA_VERSION,
                isConservativeEstimate = input.sex == com.joont.loseweight.domain.model.EnergySex.UNSPECIFIED,
            ),
        )
    }

    fun bmr(input: PlanInput): Double {
        val base = 10.0 * input.weightKg + 6.25 * input.heightCm - 5.0 * input.age
        return if (input.sex == com.joont.loseweight.domain.model.EnergySex.MALE) base + 5.0 else base - 161.0
    }

    fun safeGoalRange(input: PlanInput): ClosedFloatingPointRange<Double>? {
        if (!input.heightCm.isFinite() || input.heightCm <= 0 || !input.weightKg.isFinite() || input.weightKg <= 0) return null
        val h = input.heightCm / 100.0
        val minGoal = maxOf(MIN_TARGET_BMI * h * h, input.weightKg - 6.0, input.weightKg * 0.90)
        val maxGoal = input.weightKg - 0.5
        return if (minGoal <= maxGoal) minGoal..maxGoal else null
    }

    /** 与 TDD §5.1 一致：kotlin.math.round 后乘 10。 */
    fun roundTo10(value: Double): Int = (kotlin.math.round(value / 10.0) * 10.0).toInt()

    private fun formatOneDecimal(value: Double): String = ((value * 10.0).roundToInt() / 10.0).toString()
}

object MacroCalculator {
    fun forTarget(targetKcal: Int, goalWeightKg: Double): MacroTargets? {
        if (targetKcal <= 0 || !goalWeightKg.isFinite() || goalWeightKg <= 0) return null
        val proteinG = halfUp(1.4 * goalWeightKg)
        val fatG = halfUp(targetKcal * 0.25 / 9.0)
        val remainingKcal = targetKcal - proteinG * 4 - fatG * 9
        if (remainingKcal < 0) return null
        val carbsG = halfUp(remainingKcal / 4.0)
        if (carbsG < 0) return null
        return MacroTargets(kcal = targetKcal, proteinG = proteinG, fatG = fatG, carbsG = carbsG)
    }

    private fun halfUp(value: Double): Int = kotlin.math.floor(value + 0.5).toInt()
}
