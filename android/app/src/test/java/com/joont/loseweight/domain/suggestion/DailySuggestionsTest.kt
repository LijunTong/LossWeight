package com.joont.loseweight.domain.suggestion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DailySuggestionsTest {
    private fun input(
        planActive: Boolean = false,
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
    fun blankDayStartsWithFirstMealAndNeverExceedsThreeSuggestions() {
        val result = DailySuggestions.evaluate(input())

        assertEquals(DailySuggestions.MAX_COUNT, result.size)
        assertEquals(
            listOf(DailySuggestionKind.START_RECORD, DailySuggestionKind.WATER, DailySuggestionKind.MOVE),
            result.map { it.kind },
        )
        assertTrue(result.first().basis.contains("还没有饮食记录"))
        assertFalse(result.any { it.kind == DailySuggestionKind.PROTEIN })
    }

    @Test
    fun snackOnlyDayAsksToLogNextMainMealInsteadOfStartingOver() {
        val result = DailySuggestions.evaluate(input(foodEntryCount = 1, loggedMainMealCount = 0))

        val first = result.first()
        assertEquals(DailySuggestionKind.COMPLETE_MAIN_MEALS, first.kind)
        assertTrue(first.basis.contains("1 条"))
        assertFalse(result.any { it.kind == DailySuggestionKind.START_RECORD })
    }

    @Test
    fun proteinReminderWaitsForTwoLoggedMainMealsAndAnActivePlan() {
        val beforeDinner = DailySuggestions.evaluate(
            input(planActive = true, proteinTargetG = 100, foodEntryCount = 2, loggedMainMealCount = 1, proteinG = 10.0),
        )
        val afterDinner = DailySuggestions.evaluate(
            input(planActive = true, proteinTargetG = 100, foodEntryCount = 3, loggedMainMealCount = 2, proteinG = 60.0),
        )

        assertFalse(beforeDinner.any { it.kind == DailySuggestionKind.PROTEIN })
        assertEquals(DailySuggestionKind.PROTEIN, afterDinner.first().kind)
        assertTrue(afterDinner.first().basis.contains("60 g"))
        assertTrue(afterDinner.first().basis.contains("100 g"))
    }

    @Test
    fun proteinReminderSkipsRecordOnlyModeAndNearTargetIntake() {
        val recordOnly = DailySuggestions.evaluate(
            input(proteinTargetG = 100, foodEntryCount = 3, loggedMainMealCount = 3, proteinG = 10.0),
        )
        val nearTarget = DailySuggestions.evaluate(
            input(planActive = true, proteinTargetG = 100, foodEntryCount = 3, loggedMainMealCount = 3, proteinG = 85.0),
        )

        assertFalse(recordOnly.any { it.kind == DailySuggestionKind.PROTEIN })
        assertFalse(nearTarget.any { it.kind == DailySuggestionKind.PROTEIN })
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

        assertEquals(listOf(DailySuggestionKind.STEADY), result.map { it.kind })
    }

    @Test
    fun loggedExerciseOrEnoughStepsCountsAsMovement() {
        val byExercise = DailySuggestions.evaluate(
            input(foodEntryCount = 3, loggedMainMealCount = 3, waterMl = 1500, steps = 1000, exerciseMinutes = 10),
        )
        val bySteps = DailySuggestions.evaluate(
            input(foodEntryCount = 3, loggedMainMealCount = 3, waterMl = 1500, steps = 6000, exerciseMinutes = 0),
        )

        assertFalse(byExercise.any { it.kind == DailySuggestionKind.MOVE })
        assertFalse(bySteps.any { it.kind == DailySuggestionKind.MOVE })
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

        assertFalse(noGoals.any { it.kind == DailySuggestionKind.WATER || it.kind == DailySuggestionKind.MOVE })
        assertEquals(listOf(DailySuggestionKind.STEADY), done.map { it.kind })
    }
}
