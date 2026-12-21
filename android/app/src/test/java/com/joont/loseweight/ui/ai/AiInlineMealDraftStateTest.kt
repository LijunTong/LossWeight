package com.joont.loseweight.ui.ai

import com.joont.loseweight.domain.ai.AiEvidenceFact
import com.joont.loseweight.domain.ai.AiEvidenceKind
import com.joont.loseweight.domain.ai.AiFoodCandidate
import com.joont.loseweight.domain.ai.AiFoodCandidateBundle
import com.joont.loseweight.domain.ai.AiInsightContext
import com.joont.loseweight.domain.ai.AiInsightResponseProcessor
import com.joont.loseweight.domain.ai.AiInsightResponseResult
import com.joont.loseweight.domain.ai.AiInsightTask
import com.joont.loseweight.domain.ai.AiPromptComposer
import com.joont.loseweight.domain.ai.AiRequestContext
import com.joont.loseweight.domain.ai.AiContextSnapshot
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiInlineMealDraftStateTest {
    private val bundle = AiFoodCandidateBundle(
        publicCandidates = listOf(
            AiFoodCandidate("c1", "鸡胸肉", "一份", 100.0, 165, 31.0, 3.6, 0.0),
        ),
        foodIdsByCandidateId = mapOf("c1" to "internal-food-id"),
    )
    private val context = AiInsightContext(
        task = AiInsightTask.NEXT_MEAL,
        asOfEpochDay = 100,
        facts = listOf(
            AiEvidenceFact("today.remaining.kcal", AiEvidenceKind.TODAY, numberValue = 300.0, observedEpochDay = 100),
        ),
    )

    @Test
    fun `候选模式只把公开名称和份量发送给模型`() {
        val request = AiRequestContext(
            summary = AiContextSnapshot("标准摘要", listOf("每日目标")),
            guidance = context,
            requestedTask = AiInsightTask.NEXT_MEAL,
            foodCandidates = bundle,
        )

        val system = AiPromptComposer.compose(request, emptyList(), "下一餐怎么吃").first().content

        assertTrue(system.contains("鸡胸肉"))
        assertTrue(system.contains("\"candidateId\":\"c1\""))
        assertFalse(system.contains("internal-food-id"))
        assertFalse(system.contains("foodId"))
    }

    @Test
    fun `非下一餐即使传入候选也不发送`() {
        val request = AiRequestContext(
            summary = AiContextSnapshot("标准摘要", listOf()),
            guidance = context,
            requestedTask = AiInsightTask.WEIGHT_TREND,
            foodCandidates = bundle,
        )
        val system = AiPromptComposer.compose(request, emptyList(), "总结").first().content
        assertFalse(system.contains("鸡胸肉"))
    }

    @Test
    fun `模型选择本次候选才通过校验并保存本地映射`() {
        val raw = """
            {"kind":"INSIGHT","text":"可以从本机食物里选。","insight":{"task":"NEXT_MEAL",
            "primary":{"title":"先选一份方便的食物","bodyMarkdown":"打开草稿后再决定吃多少。",
            "evidenceIds":["today.remaining.kcal"],"foodCandidateId":"c1"},"alternatives":[]}}
        """.trimIndent()

        val valid = AiInsightResponseProcessor.process(raw, AiInsightTask.NEXT_MEAL, context, bundle)
        assertTrue(valid is AiInsightResponseResult.Validated)

        val invalid = AiInsightResponseProcessor.process(raw, AiInsightTask.NEXT_MEAL, context, null)
        assertTrue(invalid is AiInsightResponseResult.Fallback)
    }
}
