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
    )

    @Test
    fun blankDayGivesWholeDayMealAdviceInsteadOfAskingToRecordNextMeal() {
        val result = DailySuggestions.evaluate(input())

        assertEquals(DailySuggestions.MAX_COUNT, result.size)
        assertEquals(
            listOf(DailySuggestionKind.BALANCED_DAY, DailySuggestionKind.WATER, DailySuggestionKind.MOVE),
            result.map { it.kind },
        )
        val first = result.first()
        assertTrue(first.title.contains("今天的三餐"))
        assertTrue(first.action.contains("一掌心蛋白质"))
        assertTrue(first.action.contains("两拳蔬菜"))
        assertTrue(first.basis.contains("还没有饮食记录"))
        assertFalse(first.title.contains("记"))
        assertFalse(result.any { it.kind == DailySuggestionKind.PROTEIN })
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
        assertTrue(suggestion.title.contains("先把搭配吃均衡"))
        assertTrue(suggestion.basis.contains("1 条"))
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
            ),
        )

        assertEquals(listOf(DailySuggestionKind.WATER, DailySuggestionKind.MOVE), result.map { it.kind })
        val water = result[0]
        val move = result[1]
        assertTrue(water.title.contains("1250 ml"))
        assertTrue(water.action.contains("分几次"))
        assertTrue(water.basis.contains("250 ml"))
        assertTrue(water.basis.contains("1500 ml"))
        assertTrue(move.title.contains("5000 步"))
        assertTrue(move.action.contains("饭后散步"))
        assertTrue(move.basis.contains("1000 / 6000"))
    }

    @Test
    fun smallMovementGapSuggestsSpreadingStepsWithoutInventingAnExactWorkout() {
        val result = DailySuggestions.evaluate(
            input(
                foodEntryCount = 3,
                loggedMainMealCount = 3,
                waterMl = 1500,
                steps = 5200,
                stepGoal = 6000,
            ),
        )

        val move = result.single()
        assertEquals(DailySuggestionKind.MOVE, move.kind)
        assertTrue(move.title.contains("800 步"))
        assertTrue(move.action.contains("分散到今天的走动里"))
        assertFalse(move.action.contains("分钟"))
    }

    @Test
    fun waterAndMovementRemindersDisappearWhenRespectiveGoalsAreMet() {
        val result = DailySuggestions.evaluate(
            input(
                foodEntryCount = 3,
                loggedMainMealCount = 3,
                waterMl = 1500,
                steps = 6000,
                exerciseMinutes = 0,
            ),
        )
        val byExercise = DailySuggestions.evaluate(
            input(
                foodEntryCount = 3,
                loggedMainMealCount = 3,
                waterMl = 1500,
                steps = 1000,
                exerciseMinutes = 10,
            ),
        )

        assertEquals(listOf(DailySuggestionKind.STEADY), result.map { it.kind })
        assertFalse(byExercise.any { it.kind == DailySuggestionKind.MOVE })
    }

    @Test
    fun steadyDayMentionsRecordedTotalsWithoutClaimingUnloggedData() {
        val result = DailySuggestions.evaluate(
            input(
                foodEntryCount = 4,
                loggedMainMealCount = 3,
                waterMl = 1600,
                steps = 7000,
                exerciseMinutes = 25,
            ),
        )

        val steady = result.single()
        assertEquals(DailySuggestionKind.STEADY, steady.kind)
        assertTrue(steady.basis.contains("4 条饮食"))
        assertTrue(steady.basis.contains("1600 ml"))
        assertTrue(steady.basis.contains("7000"))
        assertTrue(steady.basis.contains("25 分钟"))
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
        assertFalse(noGoals.any { it.kind == DailySuggestionKind.WATER || it.kind == DailySuggestionKind.MOVE })
        assertEquals(listOf(DailySuggestionKind.STEADY), done.map { it.kind })
    }

    @Test
    fun allDailyGapsStillCapAtThreeSuggestionsWithNutritionAndWaterFirst() {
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

        assertEquals(DailySuggestions.MAX_COUNT, result.size)
        assertEquals(
            listOf(DailySuggestionKind.ENERGY_BUDGET, DailySuggestionKind.PROTEIN, DailySuggestionKind.WATER),
            result.map { it.kind },
        )
    }

    @Test
    fun noScenarioUsesNextMealWording() {
        val inputs = listOf(
            input(),
            input(planActive = true, targetKcal = 2000, consumedKcal = 600, proteinTargetG = 100, foodEntryCount = 3, loggedMainMealCount = 2, proteinG = 50.0),
            input(planActive = true, targetKcal = 1500, consumedKcal = 1500, proteinTargetG = 100, foodEntryCount = 3, loggedMainMealCount = 3, proteinG = 85.0),
            input(foodEntryCount = 3, loggedMainMealCount = 3, waterMl = 250, steps = 1000),
            input(foodEntryCount = 3, loggedMainMealCount = 3, waterMl = 1500, steps = 6000),
        )

        inputs.flatMap { DailySuggestions.evaluate(it) }.forEach { suggestion ->
            val text = suggestion.title + suggestion.action + suggestion.basis
            assertFalse(text, text.contains("下一顿"))
            assertFalse(text, text.contains("下一餐"))
        }
    }
}
