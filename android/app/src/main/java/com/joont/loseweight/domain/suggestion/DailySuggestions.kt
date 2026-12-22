package com.joont.loseweight.domain.suggestion

import kotlin.math.roundToInt

/** 今日建议只根据已经记录的本机数据给出温和的小提醒，不调整预算或健康目标。 */
data class DailySuggestionInput(
    val planActive: Boolean = false,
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
    START_RECORD,
    COMPLETE_MAIN_MEALS,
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
    const val RULE_VERSION = "daily-suggestion-v1"
    const val MAX_COUNT = 3

    /** 已记录的蛋白质不足目标的八成时才提醒下一餐留意；不改目标，也不催促未记完的正餐。 */
    private const val PROTEIN_REMINDER_RATIO = 0.8
    private const val MIN_LOGGED_MAIN_MEALS_FOR_PROTEIN = 2

    fun evaluate(input: DailySuggestionInput): List<DailySuggestion> {
        val suggestions = mutableListOf<DailySuggestion>()
        if (input.foodEntryCount <= 0) {
            suggestions += DailySuggestion(
                kind = DailySuggestionKind.START_RECORD,
                title = "先从下一餐开始记",
                action = "不用补记以前的，下一餐吃完随手记下来就好。",
                basis = "今天还没有饮食记录。",
            )
        } else if (input.loggedMainMealCount < MIN_LOGGED_MAIN_MEALS_FOR_PROTEIN) {
            suggestions += DailySuggestion(
                kind = DailySuggestionKind.COMPLETE_MAIN_MEALS,
                title = "下一顿正餐，也顺手记一下",
                action = "下一顿吃完记一下就好，不用为了记录改变吃什么。",
                basis = if (input.loggedMainMealCount <= 0) {
                    "今天已有 ${input.foodEntryCount} 条饮食记录，还没有记下正餐。"
                } else {
                    "今天已记 ${input.loggedMainMealCount} 顿正餐。"
                },
            )
        }
        if (
            input.planActive &&
            input.loggedMainMealCount >= MIN_LOGGED_MAIN_MEALS_FOR_PROTEIN &&
            input.proteinTargetG > 0 &&
            input.proteinG < input.proteinTargetG * PROTEIN_REMINDER_RATIO
        ) {
            suggestions += DailySuggestion(
                kind = DailySuggestionKind.PROTEIN,
                title = "下一餐给蛋白质留个位置",
                action = "可以按平时喜欢的来，加一份鸡蛋、牛奶、豆腐或鱼禽肉。",
                basis = "按已记录的食物，蛋白质约 ${input.proteinG.roundToInt()} g，目标是 ${input.proteinTargetG} g。",
            )
        }
        if (input.waterGoalMl > 0 && input.waterMl < input.waterGoalMl) {
            suggestions += DailySuggestion(
                kind = DailySuggestionKind.WATER,
                title = "把水杯放在手边",
                action = "不用一次性喝完，分几次慢慢补一点。",
                basis = "今天已喝 ${input.waterMl} ml，目标是 ${input.waterGoalMl} ml。",
            )
        }
        if (input.exerciseMinutes <= 0 && input.steps < input.stepGoal) {
            suggestions += DailySuggestion(
                kind = DailySuggestionKind.MOVE,
                title = "起来活动一小会儿",
                action = "吃完饭后散散步，或伸伸腰，动几分钟都算数。",
                basis = if (input.stepGoal > 0) {
                    "今天步数 ${input.steps} / ${input.stepGoal}，还没有运动记录。"
                } else {
                    "今天还没有运动记录，步数是 ${input.steps}。"
                },
            )
        }
        if (suggestions.isEmpty()) {
            suggestions += DailySuggestion(
                kind = DailySuggestionKind.STEADY,
                title = "今天的节奏挺稳",
                action = "按自己的节奏继续，记得好好吃饭、喝水和休息。",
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
