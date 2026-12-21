package com.joont.loseweight.data.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiInsightFeedbackRulesTest {
    @Test
    fun `只接受有帮助和不适合两种评分`() {
        assertEquals("HELPFUL", AiInsightFeedbackRules.sanitizeRating("helpful"))
        assertEquals("NOT_SUITABLE", AiInsightFeedbackRules.sanitizeRating("NOT_SUITABLE"))
        assertNull(AiInsightFeedbackRules.sanitizeRating("DISLIKED"))
        assertNull(AiInsightFeedbackRules.sanitizeRating(null))
    }

    @Test
    fun `普通不适合评分不写食物避让`() {
        assertFalse(AiInsightFeedbackRules.shouldPersistAvoidance(explicitAvoid = false))
        assertTrue(AiInsightFeedbackRules.shouldPersistAvoidance(explicitAvoid = true))
    }

    @Test
    fun `避让在候选截取前排除并可完整恢复`() {
        val ranked = listOf("a", "b", "c", "d", "e", "f")
        val avoided = setOf("a", "c")
        assertEquals(listOf("b", "d", "e", "f"), AiInsightFeedbackRules.remainingCandidates(ranked, avoided, 4))
        assertEquals(listOf("a", "b", "c", "d"), AiInsightFeedbackRules.remainingCandidates(ranked, emptySet(), 4))
    }
}
