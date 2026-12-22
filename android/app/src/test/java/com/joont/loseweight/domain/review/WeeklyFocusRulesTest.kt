package com.joont.loseweight.domain.review

import com.joont.loseweight.domain.model.Phase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeeklyFocusRulesTest {
    private fun summary(effectiveDietDays: Int, proteinTargetDays: Int = 0) = WeeklyBehaviorSummary(
        windowStartEpochDay = 100,
        windowEndEpochDay = 106,
        averageWeightKg = null,
        weightChangeKg = null,
        effectiveDietDays = effectiveDietDays,
        trackedDays = effectiveDietDays,
        averageKcal = null,
        proteinTargetDays = proteinTargetDays,
        exerciseSessions = 0,
        exerciseMinutes = 0,
    )

    @Test
    fun finishedPlanKeepsHabitsRegardlessOfStage() {
        val focus = WeeklyFocusRules.evaluate(Phase.CONSOLIDATE, finished = true, summary = summary(7, 7))

        assertEquals(WeeklyFocusKind.AFTER_PLAN, focus.kind)
        assertEquals("把习惯留在生活里", focus.title)
        assertTrue(focus.action.contains("12 周已经走完"))
    }

    @Test
    fun adaptationWeeksFocusOnRecordHabitEvenWhenRecordsAreSparse() {
        val withNoRecords = WeeklyFocusRules.evaluate(Phase.ADAPT, finished = false, summary = null)
        val withRecords = WeeklyFocusRules.evaluate(Phase.ADAPT, finished = false, summary = summary(1))

        assertEquals(WeeklyFocusKind.BUILD_RECORD, withNoRecords.kind)
        assertEquals("先把三餐记稳", withNoRecords.title)
        assertEquals(WeeklyFocusKind.BUILD_RECORD, withRecords.kind)
        assertTrue(withNoRecords.action.contains("不用急着改预算"))
        assertTrue(withNoRecords.reason.contains("前两周"))
    }

    @Test
    fun sparseRecentWeekAsksToCompleteRecordsWithoutBackfilling() {
        val focus = WeeklyFocusRules.evaluate(Phase.STEADY, finished = false, summary = summary(3))

        assertEquals(WeeklyFocusKind.REBUILD_RECORD, focus.kind)
        assertEquals("这周先把三餐记全", focus.title)
        assertTrue(focus.reason.contains("3 天"))
        assertTrue(focus.reason.contains("记录还不够连续"))
        assertTrue(focus.action.contains("不用补记以前的"))
    }

    @Test
    fun nullSummaryAfterAdaptationIsTreatedAsNoCompleteRecordDays() {
        val focus = WeeklyFocusRules.evaluate(Phase.STEADY, finished = false, summary = null)

        assertEquals(WeeklyFocusKind.REBUILD_RECORD, focus.kind)
        assertTrue(focus.reason.contains("最近 7 天还没有"))
    }

    @Test
    fun fourEffectiveDaysIsEnoughToKeepSteadyWithoutUsingProteinOrWeightFields() {
        val focus = WeeklyFocusRules.evaluate(Phase.STEADY, finished = false, summary = summary(4, proteinTargetDays = 0))

        assertEquals(WeeklyFocusKind.KEEP_STEADY, focus.kind)
        assertEquals("照现在的节奏继续", focus.title)
        assertTrue(focus.reason.contains("4 天"))
        assertTrue(focus.action.contains("不用额外加码"))
    }

    @Test
    fun establishedConsolidationFocusesOnMakingTheHabitLast() {
        val focus = WeeklyFocusRules.evaluate(Phase.CONSOLIDATE, finished = false, summary = summary(5, 1))

        assertEquals(WeeklyFocusKind.CONSOLIDATE_HABIT, focus.kind)
        assertEquals("把吃法练成习惯", focus.title)
        assertTrue(focus.reason.contains("第 9–12 周"))
        assertTrue(focus.action.contains("不用再加更严的规则"))
        assertTrue(focus.action.contains("找到之后也能继续的方式"))
    }

    @Test
    fun sparseConsolidationStillPrioritizesRecordsBeforeHabit() {
        val focus = WeeklyFocusRules.evaluate(Phase.CONSOLIDATE, finished = false, summary = summary(3))

        assertEquals(WeeklyFocusKind.REBUILD_RECORD, focus.kind)
    }

    @Test
    fun missingPhaseUsesSteadyGuidanceUnlessPlanIsFinished() {
        val focus = WeeklyFocusRules.evaluate(null, finished = false, summary = summary(6))

        assertEquals(WeeklyFocusKind.KEEP_STEADY, focus.kind)
    }
}
