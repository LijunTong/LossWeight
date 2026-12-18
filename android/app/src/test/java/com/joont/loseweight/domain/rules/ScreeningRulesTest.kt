package com.joont.loseweight.domain.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreeningRulesTest {
    @Test
    fun healthyAdultPassesWithoutReasons() {
        val result = ScreeningRules.evaluate(ScreeningAnswers(age = 30))
        assertEquals(ScreeningStatus.PASSED, result.status)
        assertTrue(result.reasons.isEmpty())
        assertTrue(ScreeningRules.canGeneratePlan(result))
    }

    @Test
    fun everyGuardrailCategoryBlocksPlanGeneration() {
        val cases = listOf(
            ScreeningAnswers(age = 17) to ScreeningReason.AGE_OUT_OF_RANGE,
            ScreeningAnswers(age = 65) to ScreeningReason.AGE_OUT_OF_RANGE,
            ScreeningAnswers(age = 30, pregnancyOrMedicalNutrition = true) to ScreeningReason.PREGNANCY_OR_MEDICAL_NUTRITION,
            ScreeningAnswers(age = 30, eatingDisorderHistoryOrCurrent = true) to ScreeningReason.EATING_DISORDER,
            ScreeningAnswers(age = 30, dietTreatmentConditionOrSurgery = true) to ScreeningReason.DIET_TREATMENT_CONDITION,
            ScreeningAnswers(age = 30, weightAffectingMedication = true) to ScreeningReason.WEIGHT_AFFECTING_MEDICATION,
            ScreeningAnswers(age = 30, otherRecentMedicalWarning = true) to ScreeningReason.OTHER_RECENT_MEDICAL_WARNING,
        )
        cases.forEach { (answers, expected) ->
            val result = ScreeningRules.evaluate(answers)
            assertEquals(ScreeningStatus.BLOCKED, result.status)
            assertTrue("应命中 $expected", expected in result.reasons)
            assertFalse(ScreeningRules.canGeneratePlan(result))
        }
    }

    @Test
    fun multipleHitsAreAllReported() {
        val result = ScreeningRules.evaluate(
            ScreeningAnswers(age = 16, eatingDisorderHistoryOrCurrent = true, weightAffectingMedication = true),
        )
        assertEquals(
            setOf(ScreeningReason.AGE_OUT_OF_RANGE, ScreeningReason.EATING_DISORDER, ScreeningReason.WEIGHT_AFFECTING_MEDICATION),
            result.reasons.toSet(),
        )
    }

    @Test
    fun manualOnlyModeNeverAllowsPlan() {
        val blocked = ScreeningRules.evaluate(ScreeningAnswers(age = 30, dietTreatmentConditionOrSurgery = true))
        val manual = ScreeningRules.manualOnly(blocked)
        assertEquals(ScreeningStatus.MANUAL_ONLY, manual.status)
        assertFalse(manual.isPassed)
        assertFalse(ScreeningRules.canGeneratePlan(manual))
    }

    @Test
    fun outdatedOrMissingRuleResultCannotGeneratePlan() {
        assertFalse(ScreeningRules.canGeneratePlan(null))
        val old = ScreeningResult(ScreeningStatus.PASSED, emptyList(), "screen-v0")
        assertFalse(ScreeningRules.canGeneratePlan(old))
        val saved = SavedScreening(ScreeningStatus.PASSED, emptyList(), "screen-v1", 1L)
        assertEquals(ScreeningStatus.PASSED, saved.toResultOrNull()!!.status)
        assertFalse(SavedScreening(ScreeningStatus.PASSED, emptyList(), "screen-v0", 1L).isCurrent)
    }
}
