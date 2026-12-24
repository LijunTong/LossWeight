package com.joont.loseweight.domain.suggestion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DailySuggestionsTest {
    private fun input(
        planActive: Boolean = false,
        targetKcal: Int = 0,
        consumedKcal: Int = 0,
        proteinTargetG: Int = 0,
        foodEntryCount: Int = 0,
        loggedMainMealCount: Int = 0,
        proteinG: Double = 0.0,
        waterMl: Int = 0,
        waterGoalMl: Int = 1500,
        steps: Int = 0,
        stepGoal: Int = 6000,
        exerciseMinutes: Int = 0,
        exerciseGoalMinutes: Int = 0,
        loggedExercises: List<LoggedExercise> = emptyList(),
    ) = DailySuggestionInput(
        planActive = planActive,
        targetKcal = targetKcal,
        consumedKcal = consumedKcal,
        proteinTargetG = proteinTargetG,
        foodEntryCount = foodEntryCount,
        loggedMainMealCount = loggedMainMealCount,
        proteinG = proteinG,
        waterMl = waterMl,
        waterGoalMl = waterGoalMl,
        steps = steps,
        stepGoal = stepGoal,
        exerciseMinutes = exerciseMinutes,
        exerciseGoalMinutes = exerciseGoalMinutes,
        loggedExercises = loggedExercises,
    )

    private fun DailySuggestion.allText(): String = title + action + basis

    @Test
    fun blankDayGivesWholeDayMealAdviceInsteadOfAskingToRecordNextMeal() {
        val result = DailySuggestions.evaluate(input(exerciseGoalMinutes = 30))

        assertEquals(DailySuggestions.MAX_COUNT, result.size)
        assertEquals(
            listOf(DailySuggestionKind.BALANCED_DAY, DailySuggestionKind.WATER, DailySuggestionKind.EXERCISE),
            result.map { it.kind },
        )
        val first = result.first()
        assertTrue(first.title.contains("今天的三餐"))
        assertTrue(first.action.contains("一掌心蛋白质"))
        assertTrue(first.action.contains("两拳蔬菜"))
        assertTrue(first.basis.contains("还没有饮食记录"))
        assertFalse(first.title.contains("记"))
        assertFalse(result.any { it.kind == DailySuggestionKind.PROTEIN })
        val exercise = result[2]
        assertTrue(exercise.title.contains("快走 30 分钟"))
        assertTrue(exercise.action.contains("能说话"))
        assertTrue(exercise.basis.contains("MET 4.3"))
        assertTrue(exercise.basis.contains("0 / 6000"))
    }

    @Test
    fun partialDayKeepsBalancedAdviceAndDoesNotPretendToKnowFullDayTotals() {
        val result = DailySuggestions.evaluate(
            input(
                planActive = true,
                targetKcal = 1500,
                consumedKcal = 300,
                proteinTargetG = 100,
                foodEntryCount = 1,
                loggedMainMealCount = 0,
                proteinG = 10.0,
                waterMl = 1500,
                steps = 6000,
            ),
        )

        val suggestion = result.single()
        assertEquals(DailySuggestionKind.BALANCED_DAY, suggestion.kind)
        assertTrue(suggestion.title.contains("蛋白质约 10 g"))
        assertTrue(suggestion.title.contains("下一餐先补一份"))
        assertTrue(suggestion.action.contains("下一餐优先选"))
        assertTrue(suggestion.basis.contains("1 条"))
        assertTrue(suggestion.basis.contains("约 300 kcal"))
        assertTrue(suggestion.basis.contains("暂不估算全天热量"))
        assertFalse(result.any { it.kind == DailySuggestionKind.ENERGY_BUDGET || it.kind == DailySuggestionKind.PROTEIN })
    }

    @Test
    fun remainingEnergySuggestionGivesAmountAndDailyMealComposition() {
        val result = DailySuggestions.evaluate(
            input(
                planActive = true,
                targetKcal = 1500,
                consumedKcal = 700,
                proteinTargetG = 100,
                foodEntryCount = 3,
                loggedMainMealCount = 2,
                proteinG = 85.0,
                waterMl = 1500,
                steps = 6000,
            ),
        )

        val suggestion = result.single()
        assertEquals(DailySuggestionKind.ENERGY_BUDGET, suggestion.kind)
        assertTrue(suggestion.title.contains("800 kcal"))
        assertTrue(suggestion.action.contains("一掌心蛋白质"))
        assertTrue(suggestion.action.contains("一拳主食"))
        assertTrue(suggestion.action.contains("两拳蔬菜"))
        assertTrue(suggestion.basis.contains("700"))
        assertTrue(suggestion.basis.contains("1500"))
    }

    @Test
    fun smallerRemainingBudgetSuggestsLighterMealWithoutFramingItAsNextMeal() {
        val result = DailySuggestions.evaluate(
            input(
                planActive = true,
                targetKcal = 1500,
                consumedKcal = 1250,
                proteinTargetG = 100,
                foodEntryCount = 3,
                loggedMainMealCount = 2,
                proteinG = 90.0,
                waterMl = 1500,
                steps = 6000,
            ),
        )

        val suggestion = result.single()
        assertEquals(DailySuggestionKind.ENERGY_BUDGET, suggestion.kind)
        assertTrue(suggestion.title.contains("250 kcal"))
        assertTrue(suggestion.action.contains("轻一点"))
        assertTrue(suggestion.action.contains("主食取小份"))
        assertFalse(suggestion.title.contains("下一"))
        assertFalse(suggestion.action.contains("下一"))
    }

    @Test
    fun nearOrOverBudgetNeverAdvisesSkippingMealsOrCompensating() {
        val nearBudget = DailySuggestions.evaluate(
            input(
                planActive = true,
                targetKcal = 1500,
                consumedKcal = 1420,
                proteinTargetG = 100,
                foodEntryCount = 3,
                loggedMainMealCount = 2,
                proteinG = 90.0,
                waterMl = 1500,
                steps = 6000,
            ),
        ).single()
        val overBudget = DailySuggestions.evaluate(
            input(
                planActive = true,
                targetKcal = 1500,
                consumedKcal = 1600,
                proteinTargetG = 100,
                foodEntryCount = 3,
                loggedMainMealCount = 2,
                proteinG = 90.0,
                waterMl = 1500,
                steps = 6000,
            ),
        ).single()

        assertEquals(DailySuggestionKind.ENERGY_BUDGET, nearBudget.kind)
        assertTrue(nearBudget.title.contains("预算附近"))
        assertTrue(nearBudget.action.contains("不用硬塞"))
        assertTrue(nearBudget.action.contains("不用跳餐"))
        assertEquals(DailySuggestionKind.ENERGY_BUDGET, overBudget.kind)
        assertTrue(overBudget.title.contains("100 kcal"))
        assertTrue(overBudget.action.contains("不用补偿"))
        assertTrue(overBudget.action.contains("明天照常"))
        assertFalse(overBudget.action.contains("少吃"))
    }

    @Test
    fun proteinShortfallSuggestsConcreteEverydayFoodsAcrossTheDay() {
        val result = DailySuggestions.evaluate(
            input(
                planActive = true,
                targetKcal = 2000,
                consumedKcal = 600,
                proteinTargetG = 100,
                foodEntryCount = 3,
                loggedMainMealCount = 2,
                proteinG = 60.0,
                waterMl = 1500,
                steps = 6000,
            ),
        )

        assertEquals(
            listOf(DailySuggestionKind.ENERGY_BUDGET, DailySuggestionKind.PROTEIN),
            result.map { it.kind },
        )
        val protein = result[1]
        assertTrue(protein.title.contains("40 g"))
        assertTrue(protein.action.contains("每餐放一份蛋白质"))
        assertTrue(protein.action.contains("鸡蛋"))
        assertTrue(protein.action.contains("豆腐"))
        assertTrue(protein.basis.contains("60 g"))
        assertTrue(protein.basis.contains("100 g"))
    }

    @Test
    fun proteinAdviceWaitsForTwoLoggedMainMealsAndAnActivePlan() {
        val beforeTwoMeals = DailySuggestions.evaluate(
            input(
                planActive = true,
                targetKcal = 2000,
                consumedKcal = 400,
                proteinTargetG = 100,
                foodEntryCount = 2,
                loggedMainMealCount = 1,
                proteinG = 10.0,
                waterMl = 1500,
                steps = 6000,
            ),
        )
        val recordOnly = DailySuggestions.evaluate(
            input(
                proteinTargetG = 100,
                foodEntryCount = 3,
                loggedMainMealCount = 3,
                proteinG = 10.0,
                waterMl = 1500,
                steps = 6000,
            ),
        )
        val nearTarget = DailySuggestions.evaluate(
            input(
                planActive = true,
                targetKcal = 1500,
                consumedKcal = 1500,
                proteinTargetG = 100,
                foodEntryCount = 3,
                loggedMainMealCount = 3,
                proteinG = 85.0,
                waterMl = 1500,
                steps = 6000,
            ),
        )

        assertFalse(beforeTwoMeals.any { it.kind == DailySuggestionKind.PROTEIN })
        assertEquals(listOf(DailySuggestionKind.BALANCED_DAY), beforeTwoMeals.map { it.kind })
        assertFalse(recordOnly.any { it.kind == DailySuggestionKind.PROTEIN })
        assertEquals(listOf(DailySuggestionKind.STEADY), recordOnly.map { it.kind })
        assertFalse(nearTarget.any { it.kind == DailySuggestionKind.PROTEIN })
    }

    @Test
    fun waterAndMovementSuggestionsGiveRemainingAmountsForTheDay() {
        val result = DailySuggestions.evaluate(
            input(
                foodEntryCount = 3,
                loggedMainMealCount = 3,
                waterMl = 250,
                waterGoalMl = 1500,
                steps = 1000,
                stepGoal = 6000,
                exerciseMinutes = 0,
                exerciseGoalMinutes = 30,
            ),
        )

        assertEquals(listOf(DailySuggestionKind.WATER, DailySuggestionKind.EXERCISE), result.map { it.kind })
        val water = result[0]
        val exercise = result[1]
        assertTrue(water.title.contains("1250 ml"))
        assertTrue(water.action.contains("分几次"))
        assertTrue(water.basis.contains("250 ml"))
        assertTrue(water.basis.contains("1500 ml"))
        assertTrue(exercise.title.contains("快走 30 分钟"))
        assertTrue(exercise.action.contains("能说话"))
        assertTrue(exercise.basis.contains("1000 / 6000"))
        assertTrue(exercise.basis.contains("MET 4.3"))
    }

    @Test
    fun stepGapSelectsBriskWalkWithCatalogMetAndConcreteDuration() {
        val result = DailySuggestions.evaluate(
            input(
                foodEntryCount = 3,
                loggedMainMealCount = 3,
                waterMl = 1500,
                steps = 5200,
                stepGoal = 6000,
                exerciseGoalMinutes = 30,
            ),
        )

        val exercise = result.single()
        assertEquals(DailySuggestionKind.EXERCISE, exercise.kind)
        assertTrue(exercise.title.contains("快走 30 分钟"))
        assertTrue(exercise.action.contains("能说话"))
        assertTrue(exercise.action.contains("可以拆成几段"))
        assertTrue(exercise.basis.contains("5200 / 6000"))
        assertTrue(exercise.basis.contains("MET 4.3"))
    }

    @Test
    fun loggedExerciseIsAcknowledgedAndNextStepUsesRemainingMinutes() {
        val result = DailySuggestions.evaluate(
            input(
                foodEntryCount = 3,
                loggedMainMealCount = 3,
                waterMl = 1500,
                steps = 1000,
                stepGoal = 6000,
                exerciseMinutes = 10,
                exerciseGoalMinutes = 30,
                loggedExercises = listOf(LoggedExercise("strength", "力量训练", 10)),
            ),
        )

        val exercise = result.single()
        assertEquals(DailySuggestionKind.EXERCISE, exercise.kind)
        assertTrue(exercise.title.contains("晚点再快走 20 分钟"))
        assertTrue(exercise.action.contains("力量训练 10 分钟"))
        assertTrue(exercise.action.contains("还差 20 分钟"))
        assertTrue(exercise.action.contains("步速比平时快"))
        assertTrue(exercise.basis.contains("已运动 10 分钟"))
        assertTrue(exercise.basis.contains("MET 4.3"))
        assertTrue(exercise.basis.contains("1000 / 6000"))
        assertFalse(exercise.allText().contains("还没有运动记录"))
    }

    @Test
    fun loggedExerciseMeetingGoalGivesMaintenanceAndRecoveryNotMoreWork() {
        val result = DailySuggestions.evaluate(
            input(
                foodEntryCount = 3,
                loggedMainMealCount = 3,
                waterMl = 1500,
                steps = 6000,
                stepGoal = 6000,
                exerciseMinutes = 35,
                exerciseGoalMinutes = 30,
                loggedExercises = listOf(LoggedExercise("cycle", "骑行", 35)),
            ),
        )

        val exercise = result.single()
        assertEquals(DailySuggestionKind.EXERCISE, exercise.kind)
        assertTrue(exercise.title.contains("今天已运动 35 分钟"))
        assertTrue(exercise.action.contains("达到 30 分钟目标"))
        assertTrue(exercise.action.contains("不用再加量"))
        assertTrue(exercise.action.contains("5 分钟拉伸"))
        assertTrue(exercise.basis.contains("骑行 35 分钟"))
        assertTrue(exercise.basis.contains("MET 2.3"))
        assertFalse(exercise.action.contains("再骑行"))
        assertFalse(exercise.action.contains("还差"))
    }

    @Test
    fun exerciseAdviceWithRecordButNoGoalStatesUncertaintyInsteadOfInventingATarget() {
        val result = DailySuggestions.evaluate(
            input(
                foodEntryCount = 3,
                loggedMainMealCount = 3,
                waterMl = 1500,
                steps = 6000,
                exerciseMinutes = 20,
                exerciseGoalMinutes = 0,
                loggedExercises = listOf(LoggedExercise("yoga", "瑜伽", 20)),
            ),
        )

        val exercise = result.single()
        assertEquals(DailySuggestionKind.EXERCISE, exercise.kind)
        assertTrue(exercise.title.contains("今天已运动 20 分钟"))
        assertTrue(exercise.action.contains("保持这个节奏"))
        assertTrue(exercise.action.contains("还没设置每日运动目标"))
        assertTrue(exercise.basis.contains("瑜伽 20 分钟"))
        assertTrue(exercise.basis.contains("无法判断还差多少"))
        assertTrue(exercise.action.contains("5 分钟拉伸"))
        assertTrue(exercise.basis.contains("MET 2.3"))
        assertFalse(exercise.allText().contains("还差 20"))
        assertFalse(exercise.allText().contains("去记录"))
    }

    @Test
    fun exerciseWithoutStepGoalUsesCycleAndNeverPromptsWalking() {
        val result = DailySuggestions.evaluate(
            input(
                foodEntryCount = 3,
                loggedMainMealCount = 3,
                waterMl = 1500,
                steps = 0,
                stepGoal = 0,
                exerciseGoalMinutes = 30,
            ),
        )

        val exercise = result.single()
        assertEquals(DailySuggestionKind.EXERCISE, exercise.kind)
        assertTrue(exercise.title.contains("骑行 30 分钟"))
        assertTrue(exercise.action.contains("能说话"))
        assertTrue(exercise.basis.contains("MET 6.8"))
        val text = exercise.allText()
        assertFalse(text.contains("走路"))
        assertFalse(text.contains("步行"))
        assertFalse(text.contains("快走"))
        assertFalse(text.contains("步数"))
    }

    @Test
    fun metStepGoalSelectsCycleAndLeavesStepProgressOut() {
        val result = DailySuggestions.evaluate(
            input(
                foodEntryCount = 3,
                loggedMainMealCount = 3,
                waterMl = 1500,
                steps = 6000,
                stepGoal = 6000,
                exerciseGoalMinutes = 30,
            ),
        )

        val exercise = result.single()
        assertTrue(exercise.title.contains("骑行 30 分钟"))
        assertTrue(exercise.action.contains("平路骑行"))
        assertFalse(exercise.allText().contains("步数"))
        assertFalse(exercise.allText().contains("快走"))
    }

    @Test
    fun exerciseEntersWithFoodAndWaterWithoutDroppingEitherOrExceedingThree() {
        val result = DailySuggestions.evaluate(
            input(
                planActive = true,
                targetKcal = 2000,
                consumedKcal = 600,
                proteinTargetG = 100,
                foodEntryCount = 3,
                loggedMainMealCount = 2,
                proteinG = 50.0,
                waterMl = 250,
                steps = 1000,
                exerciseGoalMinutes = 30,
            ),
        )

        assertEquals(DailySuggestions.MAX_COUNT, result.size)
        assertEquals(
            listOf(DailySuggestionKind.ENERGY_BUDGET, DailySuggestionKind.WATER, DailySuggestionKind.EXERCISE),
            result.map { it.kind },
        )
        val diet = result[0]
        assertTrue(diet.title.contains("1400 kcal"))
        assertTrue(diet.title.contains("蛋白质还差约 50 g"))
        assertTrue(diet.action.contains("鸡蛋"))
        assertTrue(diet.basis.contains("600 / 2000 kcal"))
        assertTrue(diet.basis.contains("50 / 100 g"))
        assertTrue(result[1].title.contains("1250 ml"))
        assertTrue(result[2].allText().contains("快走 30 分钟"))
        assertFalse(result.any { it.kind == DailySuggestionKind.PROTEIN })
        assertEquals(3, result.size)
    }

    @Test
    fun withoutExerciseGoalTheExistingEnergyProteinWaterOrderIsUnchanged() {
        val result = DailySuggestions.evaluate(
            input(
                planActive = true,
                targetKcal = 2000,
                consumedKcal = 600,
                proteinTargetG = 100,
                foodEntryCount = 3,
                loggedMainMealCount = 2,
                proteinG = 50.0,
                waterMl = 250,
                steps = 1000,
            ),
        )

        assertEquals(
            listOf(DailySuggestionKind.ENERGY_BUDGET, DailySuggestionKind.PROTEIN, DailySuggestionKind.WATER),
            result.map { it.kind },
        )
        assertFalse(result.any { it.kind == DailySuggestionKind.EXERCISE })
        assertFalse(result.first().title.contains("蛋白质"))
    }

    @Test
    fun loggedExerciseDoesNotDisplaceWaterReminder() {
        val result = DailySuggestions.evaluate(
            input(
                foodEntryCount = 3,
                loggedMainMealCount = 3,
                waterMl = 250,
                waterGoalMl = 1500,
                steps = 6000,
                stepGoal = 6000,
                exerciseMinutes = 15,
                exerciseGoalMinutes = 30,
                loggedExercises = listOf(LoggedExercise("walk", "步行", 15)),
            ),
        )

        assertEquals(listOf(DailySuggestionKind.WATER, DailySuggestionKind.EXERCISE), result.map { it.kind })
        val exercise = result[1]
        assertTrue(exercise.title.contains("晚点再骑行 15 分钟"))
        assertTrue(exercise.action.contains("步行 15 分钟"))
    }

    @Test
    fun exerciseDoesNotChangeEnergyBudgetSuggestionOrAddBackToIntake() {
        val base = input(
            planActive = true,
            targetKcal = 2000,
            consumedKcal = 600,
            proteinTargetG = 100,
            foodEntryCount = 3,
            loggedMainMealCount = 2,
            proteinG = 90.0,
            waterMl = 1500,
            steps = 6000,
        )
        val withExercise = input(
            planActive = true,
            targetKcal = 2000,
            consumedKcal = 600,
            proteinTargetG = 100,
            foodEntryCount = 3,
            loggedMainMealCount = 2,
            proteinG = 90.0,
            waterMl = 1500,
            steps = 6000,
            exerciseMinutes = 45,
            exerciseGoalMinutes = 30,
            loggedExercises = listOf(LoggedExercise("run", "跑步", 45)),
        )

        val withoutExercise = DailySuggestions.evaluate(base).single()
        val withExerciseResult = DailySuggestions.evaluate(withExercise)
        assertEquals(DailySuggestionKind.ENERGY_BUDGET, withExerciseResult.first().kind)
        assertEquals(withoutExercise, withExerciseResult.first())
        assertTrue(withExerciseResult.first().title.contains("1400 kcal"))
        assertEquals(DailySuggestionKind.EXERCISE, withExerciseResult[1].kind)
        assertFalse(withExerciseResult.first().allText().contains("运动"))
    }

    @Test
    fun waterAndMovementRemindersDisappearWhenRespectiveGoalsAreMet() {
        val result = DailySuggestions.evaluate(
            input(
                foodEntryCount = 3,
                loggedMainMealCount = 3,
                waterMl = 1500,
                steps = 6000,
                exerciseGoalMinutes = 0,
            ),
        )
        val byExercise = DailySuggestions.evaluate(
            input(
                foodEntryCount = 3,
                loggedMainMealCount = 3,
                waterMl = 1500,
                steps = 1000,
                exerciseMinutes = 10,
                exerciseGoalMinutes = 10,
                loggedExercises = listOf(LoggedExercise("walk", "步行", 10)),
            ),
        )

        assertEquals(listOf(DailySuggestionKind.STEADY), result.map { it.kind })
        assertEquals(listOf(DailySuggestionKind.EXERCISE), byExercise.map { it.kind })
        assertFalse(byExercise.any { it.kind == DailySuggestionKind.WATER })
    }

    @Test
    fun steadyDayMentionsRecordedTotalsWithoutClaimingUnloggedData() {
        val result = DailySuggestions.evaluate(
            input(
                foodEntryCount = 4,
                loggedMainMealCount = 3,
                waterMl = 1600,
                steps = 7000,
                exerciseMinutes = 0,
                exerciseGoalMinutes = 0,
            ),
        )

        val steady = result.single()
        assertEquals(DailySuggestionKind.STEADY, steady.kind)
        assertTrue(steady.basis.contains("4 条饮食"))
        assertTrue(steady.basis.contains("1600 ml"))
        assertTrue(steady.basis.contains("7000"))
        assertFalse(steady.basis.contains("运动"))
    }

    @Test
    fun zeroGoalsDoNotProduceNoiseOrEmptySuggestions() {
        val noGoals = DailySuggestions.evaluate(
            input(foodEntryCount = 1, loggedMainMealCount = 1, waterGoalMl = 0, stepGoal = 0),
        )
        val done = DailySuggestions.evaluate(
            input(foodEntryCount = 3, loggedMainMealCount = 3, waterGoalMl = 0, stepGoal = 0),
        )

        assertEquals(listOf(DailySuggestionKind.BALANCED_DAY), noGoals.map { it.kind })
        assertFalse(noGoals.any { it.kind == DailySuggestionKind.WATER || it.kind == DailySuggestionKind.EXERCISE })
        assertEquals(listOf(DailySuggestionKind.STEADY), done.map { it.kind })
    }

    @Test
    fun noScenarioUsesNextMealWording() {
        val inputs = listOf(
            input(),
            input(exerciseGoalMinutes = 30),
            input(
                planActive = true,
                targetKcal = 2000,
                consumedKcal = 600,
                proteinTargetG = 100,
                foodEntryCount = 3,
                loggedMainMealCount = 2,
                proteinG = 50.0,
                exerciseGoalMinutes = 30,
            ),
            input(
                planActive = true,
                targetKcal = 1500,
                consumedKcal = 1500,
                proteinTargetG = 100,
                foodEntryCount = 3,
                loggedMainMealCount = 3,
                proteinG = 85.0,
                exerciseMinutes = 30,
                exerciseGoalMinutes = 30,
                loggedExercises = listOf(LoggedExercise("brisk_walk", "快走", 30)),
            ),
            input(foodEntryCount = 3, loggedMainMealCount = 3, waterMl = 250, steps = 1000, exerciseGoalMinutes = 30),
            input(foodEntryCount = 3, loggedMainMealCount = 3, waterMl = 1500, steps = 6000, exerciseGoalMinutes = 30),
        )

        inputs.flatMap { DailySuggestions.evaluate(it) }.forEach { suggestion ->
            val text = suggestion.allText()
            assertFalse(text, text.contains("下一顿"))
            assertFalse(text, text.contains("下一餐"))
        }
    }
}
