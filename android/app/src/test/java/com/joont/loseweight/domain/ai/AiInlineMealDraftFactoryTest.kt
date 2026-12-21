package com.joont.loseweight.domain.ai

import com.joont.loseweight.domain.model.MealType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate

class AiInlineMealDraftFactoryTest {
    private val today = LocalDate.of(2026, 2, 14)
    private val bundle = AiFoodCandidateBundle(
        publicCandidates = listOf(
            AiFoodCandidate(
                candidateId = "c1",
                name = "鸡胸肉",
                portionLabel = "一小份",
                grams = 100.0,
                kcal = 165,
                proteinG = 31.0,
                fatG = 3.6,
                carbsG = 0.0,
            ),
        ),
        foodIdsByCandidateId = mapOf("c1" to "internal-chicken-id"),
    )

    @Test
    fun `候选只在本机转成带内部匹配 ID 的草稿`() {
        val draft = AiInlineMealDraftFactory.create(bundle, "c1", today, MealType.DINNER)

        assertEquals(today.toString(), draft.date)
        assertEquals(MealType.DINNER.name, draft.meal)
        assertEquals("鸡胸肉", draft.name)
        assertEquals(100.0, draft.grams!!, 0.0)
        assertEquals("internal-chicken-id", draft.matchedFoodId)
        assertEquals(165.0, draft.kcal!!, 0.0)
        assertEquals(31.0, draft.proteinG!!, 0.0)
        assertNotNull(draft.assumptions.firstOrNull())
    }

    @Test
    fun `缺失候选编号时拒绝生成草稿`() {
        assertThrows(IllegalArgumentException::class.java) {
            AiInlineMealDraftFactory.create(bundle, "c9", today, MealType.DINNER)
        }
    }

    @Test
    fun `同一来源和候选生成固定消息 ID`() {
        val first = AiInlineMealDraftFactory.messageId("source-message", "c1")
        val second = AiInlineMealDraftFactory.messageId("source-message", "c1")
        val other = AiInlineMealDraftFactory.messageId("source-message", "c2")

        assertEquals(first, second)
        assertNotEquals(first, other)
    }
}
