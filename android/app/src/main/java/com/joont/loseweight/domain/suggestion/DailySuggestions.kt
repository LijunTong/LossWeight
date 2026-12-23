package com.joont.loseweight.domain.suggestion

import kotlin.math.roundToInt

/** 今日建议只根据已经记录的本机数据，给出针对当天的吃、喝、动安排，不调整预算或健康目标。 */
data class DailySuggestionInput(
    val planActive: Boolean = false,
    val targetKcal: Int = 0,
    val consumedKcal: Int = 0,
    val proteinTargetG: Int = 0,
    val foodEntryCount: Int = 0,
    val loggedMainMealCount: Int = 0,
    val proteinG: Double = 0.0,
    val waterMl: Int = 0,
    val waterGoalMl: Int = 0,
    val steps: Int = 0,
    val stepGoal: Int = 0,
    val exerciseMinutes: Int = 0,
)

enum class DailySuggestionKind {
    BALANCED_DAY,
    ENERGY_BUDGET,
    PROTEIN,
    WATER,
    MOVE,
    STEADY,
}

data class DailySuggestion(
    val kind: DailySuggestionKind,
    val title: String,
    val action: String,
    val basis: String,
)

object DailySuggestions {
    const val RULE_VERSION = "daily-suggestion-v2"
    const val MAX_COUNT = 3

    /** 当天至少记下两顿正餐，才把已记热量和蛋白质与计划对比，避免把没记全的一餐当成真实缺口。 */
    private const val MIN_LOGGED_MAIN_MEALS_FOR_DAILY_TOTALS = 2

    /** 蛋白质低于目标八成时，才给全天补蛋白质的具体吃法。 */
    private const val PROTEIN_REMINDER_RATIO = 0.8

    private const val ENERGY_COMFORT_MARGIN_KCAL = 150
    private const val BIG_REMAINING_KCAL = 500
    private const val STEP_SPLIT_GAP = 2000

    fun evaluate(input: DailySuggestionInput): List<DailySuggestion> {
        val suggestions = mutableListOf<DailySuggestion>()
        val hasEnoughFoodData = input.foodEntryCount > 0 &&
            input.loggedMainMealCount >= MIN_LOGGED_MAIN_MEALS_FOR_DAILY_TOTALS

        if (!hasEnoughFoodData) {
            suggestions += DailySuggestion(
                kind = DailySuggestionKind.BALANCED_DAY,
                title = if (input.foodEntryCount <= 0) "今天的三餐，试着这样搭" else "今天的三餐，先把搭配吃均衡",
                action = "每餐放上一掌心蛋白质、一拳主食和一到两拳蔬菜；鱼禽肉、蛋、奶和豆制品可以换着吃，烹调少油。",
                basis = if (input.foodEntryCount <= 0) {
                    "今天还没有饮食记录，先给出一份不依赖记录的整天吃法。"
                } else {
                    "今天已有 ${input.foodEntryCount} 条饮食记录，正餐还不足两顿，暂不估算全天热量。"
                },
            )
        }

        if (input.planActive && input.targetKcal > 0 && hasEnoughFoodData) {
            val remainingKcal = input.targetKcal - input.consumedKcal
            val basis = "按已记录饮食估算，今天已摄入约 ${input.consumedKcal} kcal，计划预算是 ${input.targetKcal} kcal。"
            suggestions += when {
                remainingKcal >= ENERGY_COMFORT_MARGIN_KCAL -> DailySuggestion(
                    kind = DailySuggestionKind.ENERGY_BUDGET,
                    title = "今天还有约 $remainingKcal kcal 可以安排",
                    action = if (remainingKcal >= BIG_REMAINING_KCAL) {
                        "剩下的餐可以按「一掌心蛋白质、一拳主食、一到两拳蔬菜」来搭，烹调少油，吃到舒服就好。"
                    } else {
                        "剩下的餐可以轻一点：一份蛋白质配一到两拳蔬菜，主食取小份。"
                    },
                    basis = basis,
                )
                remainingKcal >= 0 -> DailySuggestion(
                    kind = DailySuggestionKind.ENERGY_BUDGET,
                    title = "今天已经吃到预算附近",
                    action = "余下的餐按饿不饿来安排，不用硬塞，也不用跳餐。",
                    basis = basis,
                )
                else -> DailySuggestion(
                    kind = DailySuggestionKind.ENERGY_BUDGET,
                    title = "今天已超过预算约 ${-remainingKcal} kcal",
                    action = "不用补偿或跳过哪一餐，今天按平常的节奏继续，明天照常吃就好。",
                    basis = basis,
                )
            }
        }

        if (
            input.planActive &&
            hasEnoughFoodData &&
            input.proteinTargetG > 0 &&
            input.proteinG < input.proteinTargetG * PROTEIN_REMINDER_RATIO
        ) {
            val proteinGap = (input.proteinTargetG - input.proteinG).roundToInt().coerceAtLeast(1)
            suggestions += DailySuggestion(
                kind = DailySuggestionKind.PROTEIN,
                title = "今天蛋白质还差约 $proteinGap g",
                action = "今天的三餐里，每餐放一份蛋白质：鸡蛋、牛奶、豆浆、豆腐，或一掌心鱼禽瘦肉，选方便的就好。",
                basis = "按已记录的食物，今天蛋白质约 ${input.proteinG.roundToInt()} g，目标是 ${input.proteinTargetG} g。",
            )
        }

        if (input.waterGoalMl > 0 && input.waterMl < input.waterGoalMl) {
            val waterGapMl = input.waterGoalMl - input.waterMl
            suggestions += DailySuggestion(
                kind = DailySuggestionKind.WATER,
                title = "今天再喝约 $waterGapMl ml 水",
                action = "分几次慢慢喝，每次一小杯，不用一次喝完。",
                basis = "今天已喝 ${input.waterMl} ml，目标是 ${input.waterGoalMl} ml。",
            )
        }

        if (input.exerciseMinutes <= 0 && input.stepGoal > 0 && input.steps < input.stepGoal) {
            val stepGap = input.stepGoal - input.steps
            suggestions += DailySuggestion(
                kind = DailySuggestionKind.MOVE,
                title = "今天再走约 $stepGap 步",
                action = if (stepGap >= STEP_SPLIT_GAP) {
                    "把步数分到今天的几段路里：饭后散步、提前一站下车，走一走都算数。"
                } else {
                    "把剩下的步数分散到今天的走动里，饭后散散步就能补上一些。"
                },
                basis = "今天步数 ${input.steps} / ${input.stepGoal}，还没有运动记录。",
            )
        }

        if (suggestions.isEmpty()) {
            suggestions += DailySuggestion(
                kind = DailySuggestionKind.STEADY,
                title = "今天的节奏已经挺稳",
                action = "三餐、喝水和活动都差不多到位了，接下来按饿不饿、渴不渴来就好，不用再加码。",
                basis = buildString {
                    append("今天已记 ${input.foodEntryCount} 条饮食，喝水 ${input.waterMl} ml，步数 ${input.steps}")
                    if (input.exerciseMinutes > 0) append("，运动 ${input.exerciseMinutes} 分钟")
                    append("。")
                },
            )
        }
        return suggestions.take(MAX_COUNT)
    }
}
