package com.joont.loseweight.ui.ai

import com.joont.loseweight.domain.ai.AiFoodCandidateSource
import com.joont.loseweight.domain.ai.AiInsightTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiAdviceFeedbackStateTest {
    @Test
    fun `评分键按消息和位置隔离`() {
        assertEquals("m1|PRIMARY", adviceFeedbackKey("m1", "PRIMARY"))
        assertEquals("m1|ALTERNATIVE_1", adviceFeedbackKey("m1", "ALTERNATIVE_1"))
    }

    @Test
    fun `明显避让只影响对应候选食物`() {
        val sources = listOf(source("a"), source("b"), source("c"))
        val bundle = foodCandidateBundleFor(
            AiInsightTask.NEXT_MEAL,
            true,
            sources,
            setOf("b"),
        )!!
        assertEquals(listOf("a", "c"), bundle.publicCandidates.map { it.name })
        assertEquals(listOf("c1", "c2"), bundle.publicCandidates.map { it.candidateId })
        assertFalse(bundle.foodIdsByCandidateId.containsValue("b"))
        assertTrue(bundle.foodIdsByCandidateId.containsValue("a"))
    }

    @Test
    fun `已避让的食物候选会被标记且重置后恢复`() {
        val sources = listOf(source("a"), source("b"))
        val bundle = foodCandidateBundleFor(AiInsightTask.NEXT_MEAL, true, sources, emptySet())!!

        assertEquals(
            setOf("c1"),
            avoidedCandidateIds(bundle.foodIdsByCandidateId, setOf("a")),
        )
        assertTrue(avoidedCandidateIds(bundle.foodIdsByCandidateId, emptySet()).isEmpty())
    }

    private fun source(id: String) = AiFoodCandidateSource(
        foodId = id,
        name = id,
        portionLabel = "一份",
        defaultGrams = 100.0,
        kcalPer100g = 100.0,
        proteinPer100g = 10.0,
        fatPer100g = 2.0,
        carbsPer100g = 10.0,
        favorite = false,
        mealRank = 0,
        usageCount = 0,
    )
}
