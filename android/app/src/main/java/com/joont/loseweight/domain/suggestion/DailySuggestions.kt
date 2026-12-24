package com.joont.loseweight.domain.suggestion

import com.joont.loseweight.domain.model.ExerciseType
import com.joont.loseweight.domain.rules.ExerciseCatalog
import com.joont.loseweight.domain.rules.DailyBudgetRules
import kotlin.math.roundToInt

data class LoggedExercise(
    val typeId: String? = null,
    val name: String = "",
    val minutes: Int = 0,
)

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
    val exerciseGoalMinutes: Int = 0,
    val loggedExercises: List<LoggedExercise> = emptyList(),
)

enum class DailySuggestionKind {
    BALANCED_DAY,
    ENERGY_BUDGET,
    PROTEIN,
    WATER,
    EXERCISE,
    STEADY,
}

data class DailySuggestion(
    val kind: DailySuggestionKind,
    val title: String,
    val action: String,
    val basis: String,
)

object DailySuggestions {
    const val RULE_VERSION = "daily-suggestion-v3"
    const val MAX_COUNT = 3

    /** 蛋白质低于目标八成时，才给全天补蛋白质的具体吃法。 */
    private const val PROTEIN_REMINDER_RATIO = 0.8

    private const val ENERGY_COMFORT_MARGIN_KCAL = 150
    private const val BIG_REMAINING_KCAL = 500
    private const val RECOVERY_STRETCH_MINUTES = 5

    fun evaluate(input: DailySuggestionInput): List<DailySuggestion> {
        val suggestions = mutableListOf<DailySuggestion>()
        val hasEnoughFoodData = DailyBudgetRules.hasEnoughForWholeDay(
            input.foodEntryCount, input.loggedMainMealCount,
        )
        val exercise = exerciseSuggestion(input)
        // 有运动建议时，把同时存在的蛋白质缺口并进饮食建议，保留「饮食 + 饮水 + 运动」三条的位置。
        val foldProteinIntoDiet = exercise != null && input.planActive &&
            input.targetKcal > 0 && hasEnoughFoodData
        val foldedProteinGapG = if (foldProteinIntoDiet) proteinGapGrams(input) else null

        if (!hasEnoughFoodData) {
            val proteinGap = proteinGapGrams(input)
            val title = when {
                input.foodEntryCount <= 0 -> "今天的三餐，试着这样搭"
                proteinGap != null && input.proteinG > 0.0 ->
                    "已记蛋白质约 ${input.proteinG.roundToInt()} g，下一餐先补一份"
                input.consumedKcal > 0 -> "已记约 ${input.consumedKcal} kcal，下一餐这样搭"
                else -> "今天的三餐，先把搭配吃均衡"
            }
            val action = when {
                input.foodEntryCount <= 0 ->
                    "每餐放上一掌心蛋白质、一拳主食和一到两拳蔬菜；鱼禽肉、蛋、奶和豆制品可以换着吃，烹调少油。"
                proteinGap != null && input.proteinG > 0.0 ->
                    "已记下的先保留；下一餐优先选鸡蛋、牛奶、豆浆、豆腐或一掌心鱼禽瘦肉，再配一到两拳蔬菜，主食按平时的量来。"
                else ->
                    "已记下的先保留；下一餐放上一掌心蛋白质、一拳主食和一到两拳蔬菜，吃到舒服就好。"
            }
            suggestions += DailySuggestion(
                kind = DailySuggestionKind.BALANCED_DAY,
                title = title,
                action = action,
                basis = if (input.foodEntryCount <= 0) {
                    "今天还没有饮食记录，先给出一份不依赖记录的整天吃法。"
                } else {
                    buildString {
                        append("今天已有 ${input.foodEntryCount} 条饮食记录")
                        val recorded = buildList {
                            if (input.consumedKcal > 0) add("约 ${input.consumedKcal} kcal")
                            if (input.proteinTargetG > 0 && input.proteinG > 0) add("蛋白质约 ${input.proteinG.roundToInt()} g")
                        }
                        if (recorded.isNotEmpty()) append("（${recorded.joinToString("、")}）")
                        append("，正餐还不足两顿，暂不估算全天热量。")
                    }
                },
            )
        } else if (input.planActive && input.targetKcal > 0) {
            suggestions += energyBudgetSuggestion(input, foldedProteinGapG)
        }

        if (
            foldedProteinGapG == null &&
            input.planActive &&
            hasEnoughFoodData &&
            proteinGapGrams(input) != null
        ) {
            val proteinGap = proteinGapGrams(input) ?: 0
            suggestions += DailySuggestion(
                kind = DailySuggestionKind.PROTEIN,
                title = "今天蛋白质还差约 $proteinGap g",
                action = "今天的三餐里，每餐放一份蛋白质：鸡蛋、牛奶、豆浆、豆腐，或一掌心鱼禽瘦肉，选方便的就好。",
                basis = "按已记录食物，蛋白质约 ${input.proteinG.roundToInt()} g，目标 ${input.proteinTargetG} g。",
            )
        }

        if (input.waterGoalMl > 0 && input.waterMl < input.waterGoalMl) {
            val waterGapMl = input.waterGoalMl - input.waterMl
            suggestions += DailySuggestion(
                kind = DailySuggestionKind.WATER,
                title = "今天再喝约 $waterGapMl ml 水",
                action = "分几次慢慢喝，每次一小杯，不用一次喝完。",
                basis = "已喝 ${input.waterMl} ml，目标 ${input.waterGoalMl} ml。",
            )
        }

        exercise?.let { suggestions += it }

        if (suggestions.isEmpty()) {
            suggestions += DailySuggestion(
                kind = DailySuggestionKind.STEADY,
                title = "今天的节奏已经挺稳",
                action = "三餐、喝水和活动都差不多到位了，接下来按饿不饿、渴不渴来就好，不用再加码。",
                basis = buildString {
                    append("已记 ${input.foodEntryCount} 条饮食，喝水 ${input.waterMl} ml，步数 ${input.steps}")
                    if (input.exerciseMinutes > 0) append("，运动 ${input.exerciseMinutes} 分钟")
                    append("。")
                },
            )
        }
        return suggestions.take(MAX_COUNT)
    }

    private fun proteinGapGrams(input: DailySuggestionInput): Int? =
        if (input.proteinTargetG > 0 && input.proteinG < input.proteinTargetG * PROTEIN_REMINDER_RATIO) {
            (input.proteinTargetG - input.proteinG).roundToInt().coerceAtLeast(1)
        } else {
            null
        }

    private fun energyBudgetSuggestion(input: DailySuggestionInput, proteinGapG: Int?): DailySuggestion {
        val remainingKcal = input.targetKcal - input.consumedKcal
        val basis = if (proteinGapG == null) {
            "按已记录饮食，已摄入约 ${input.consumedKcal} kcal，预算 ${input.targetKcal} kcal。"
        } else {
            "按已记录饮食，已摄入约 ${input.consumedKcal} / ${input.targetKcal} kcal，" +
                "蛋白质约 ${input.proteinG.roundToInt()} / ${input.proteinTargetG} g。"
        }
        return when {
            remainingKcal >= ENERGY_COMFORT_MARGIN_KCAL -> DailySuggestion(
                kind = DailySuggestionKind.ENERGY_BUDGET,
                title = if (proteinGapG == null) {
                    "今天还有约 $remainingKcal kcal 可以安排"
                } else {
                    "今天还有约 $remainingKcal kcal，蛋白质还差约 $proteinGapG g"
                },
                action = when {
                    proteinGapG == null && remainingKcal >= BIG_REMAINING_KCAL ->
                        "剩下的餐可以按「一掌心蛋白质、一拳主食、一到两拳蔬菜」来搭，烹调少油，吃到舒服就好。"
                    proteinGapG == null ->
                        "剩下的餐可以轻一点：一份蛋白质配一到两拳蔬菜，主食取小份。"
                    remainingKcal >= BIG_REMAINING_KCAL ->
                        "余下的餐按「一掌心蛋白质、一拳主食、蔬菜一到两拳」来搭；" +
                            "蛋白质可以选鸡蛋、豆腐、牛奶或鱼禽瘦肉，烹调少油。"
                    else ->
                        "余下的餐可以轻一点：一份蛋白质、一到两拳蔬菜，主食取小份；" +
                            "蛋白质可以加鸡蛋、豆腐或牛奶。"
                },
                basis = basis,
            )
            remainingKcal >= 0 -> DailySuggestion(
                kind = DailySuggestionKind.ENERGY_BUDGET,
                title = if (proteinGapG == null) {
                    "今天已经吃到预算附近"
                } else {
                    "今天已经吃到预算附近，蛋白质还差约 $proteinGapG g"
                },
                action = if (proteinGapG == null) {
                    "余下的餐按饿不饿来安排，不用硬塞，也不用跳餐。"
                } else {
                    "余下的餐按饿不饿来，不用硬塞或跳餐；蛋白质可以加一份鸡蛋、豆腐或牛奶。"
                },
                basis = basis,
            )
            else -> DailySuggestion(
                kind = DailySuggestionKind.ENERGY_BUDGET,
                title = if (proteinGapG == null) {
                    "今天已超过预算约 ${-remainingKcal} kcal"
                } else {
                    "今天已超过预算约 ${-remainingKcal} kcal，蛋白质还差约 $proteinGapG g"
                },
                action = if (proteinGapG == null) {
                    "不用补偿或跳过哪一餐，今天按平常的节奏继续，明天照常吃就好。"
                } else {
                    "不用补偿或跳餐，明天照常吃；今天的餐里可以加一份鸡蛋、豆腐或牛奶补蛋白质。"
                },
                basis = basis,
            )
        }
    }

    /**
     * 运动建议只取内置运动目录里的项目与 MET，不把运动消耗加回摄入预算。
     * 有步数缺口时优先快走；没有步数目标或步数已够时给骑行，不硬提醒走路。
     */
    private fun exerciseSuggestion(input: DailySuggestionInput): DailySuggestion? {
        val doneMinutes = input.exerciseMinutes.coerceAtLeast(0)
        val goalMinutes = input.exerciseGoalMinutes.coerceAtLeast(0)
        if (goalMinutes <= 0 && doneMinutes <= 0) return null

        val useWalking = input.stepGoal > 0 && input.steps < input.stepGoal
        val exercise = ExerciseCatalog.type(
            if (useWalking) ExerciseCatalog.BRISK_WALK_ID else ExerciseCatalog.CYCLE_ID,
        )
        val stretch = ExerciseCatalog.type(ExerciseCatalog.STRETCH_ID)
        val recorded = buildRecordedSummary(input)
        val stepBasis = if (useWalking) {
            "今天步数 ${input.steps.coerceAtLeast(0)} / ${input.stepGoal}。"
        } else {
            ""
        }

        return when {
            goalMinutes <= 0 -> DailySuggestion(
                kind = DailySuggestionKind.EXERCISE,
                title = "今天已运动 $doneMinutes 分钟",
                action = "保持这个节奏；还没设置每日运动目标，先不规定还要练多久。" +
                    "晚点可以做 $RECOVERY_STRETCH_MINUTES 分钟${stretch.name}，舒缓一下。",
                basis = "今天已记录${recorded}；未设置每日运动目标，无法判断还差多少；" +
                    "${stretch.name}（${stretch.category}，MET ${stretch.met}）。",
            )

            doneMinutes <= 0 -> DailySuggestion(
                kind = DailySuggestionKind.EXERCISE,
                title = "今天${exercise.name} $goalMinutes 分钟",
                action = "${effortCue(exercise)}。可以一次完成，也可以拆成几段。",
                basis = "每日目标 $goalMinutes 分钟，今天还没有运动记录；" +
                    "${exercise.name}（${exercise.category}，MET ${exercise.met}）。$stepBasis",
            )

            doneMinutes < goalMinutes -> {
                val remainingMinutes = goalMinutes - doneMinutes
                DailySuggestion(
                    kind = DailySuggestionKind.EXERCISE,
                    title = "晚点再${exercise.name} $remainingMinutes 分钟",
                    action = "今天已记录${recorded}，还差 $remainingMinutes 分钟；${effortCue(exercise)}。",
                    basis = "今日已运动 $doneMinutes 分钟，目标 $goalMinutes 分钟；" +
                        "${exercise.name}（${exercise.category}，MET ${exercise.met}）。$stepBasis",
                )
            }

            else -> DailySuggestion(
                kind = DailySuggestionKind.EXERCISE,
                title = "今天已运动 $doneMinutes 分钟",
                action = "已达到 $goalMinutes 分钟目标，保持这个节奏，不用再加量；" +
                    "晚点做 $RECOVERY_STRETCH_MINUTES 分钟${stretch.name}放松。",
                basis = "今天已记录${recorded}，达到每日 $goalMinutes 分钟目标；" +
                    "${stretch.name}（${stretch.category}，MET ${stretch.met}）。",
            )
        }
    }

    private fun buildRecordedSummary(input: DailySuggestionInput): String {
        val exercises = input.loggedExercises.filter { it.minutes > 0 && it.name.isNotBlank() }
        if (exercises.isEmpty()) return "运动 ${input.exerciseMinutes.coerceAtLeast(0)} 分钟"
        return exercises.joinToString("、") { "${it.name} ${it.minutes} 分钟" }
    }

    private fun effortCue(exercise: ExerciseType): String = when (exercise.id) {
        ExerciseCatalog.BRISK_WALK_ID -> "步速比平时快，走到能说话、略微喘的程度"
        ExerciseCatalog.CYCLE_ID -> "平路骑行，保持能说话、比平时略喘的节奏"
        else -> "按自己舒服的节奏来"
    }
}
