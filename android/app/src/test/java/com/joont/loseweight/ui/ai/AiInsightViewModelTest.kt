package com.joont.loseweight.ui.ai

import com.joont.loseweight.data.sanitizeAiContextScope
import com.joont.loseweight.domain.ai.AiContextScope
import com.joont.loseweight.domain.ai.AiEvidenceFact
import com.joont.loseweight.domain.ai.AiEvidenceKind
import com.joont.loseweight.domain.ai.AiInsightContext
import com.joont.loseweight.domain.ai.AiInsightResponseProcessor
import com.joont.loseweight.domain.ai.AiInsightResponseResult
import com.joont.loseweight.domain.ai.AiInsightTask
import com.joont.loseweight.domain.ai.AiStoredEnvelopeCodec
import com.joont.loseweight.domain.ai.AiStoredDecodeResult
import com.joont.loseweight.domain.ai.NextStepDecision
import com.joont.loseweight.domain.ai.NextStepFocus
import com.joont.loseweight.domain.review.NutritionAssessment
import com.joont.loseweight.domain.review.RuleCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiInsightViewModelTest {
    private val assessment = NutritionAssessment(
        effectiveDietDays = 8,
        dataSufficient = true,
        averageKcal = 1450.0,
        averageProteinG = 68.0,
        averageFatG = 41.0,
        averageCarbsG = 190.0,
        calorieDeltaKcal = -50.0,
        proteinDeltaG = -15.0,
        fatDeltaG = -2.0,
        carbsDeltaG = -15.0,
        proteinTargetDays = 3,
        requiredProteinTargetDays = 5,
    )
    private val context = AiInsightContext(
        task = AiInsightTask.NEXT_STEP,
        asOfEpochDay = 100,
        facts = listOf(
            AiEvidenceFact(
                "nutrition.effective_diet_days_14",
                AiEvidenceKind.NUTRITION,
                numberValue = 8.0,
                observedEpochDay = 100,
            ),
            AiEvidenceFact(
                "nutrition.data_sufficient",
                AiEvidenceKind.NUTRITION,
                flagValue = true,
                observedEpochDay = 100,
            ),
            AiEvidenceFact(
                "nutrition.avg_kcal_effective",
                AiEvidenceKind.NUTRITION,
                numberValue = 1450.0,
                observedEpochDay = 100,
            ),
            AiEvidenceFact(
                "review.rule_code",
                AiEvidenceKind.REVIEW,
                codes = listOf("ON_TRACK"),
                observedEpochDay = 100,
            ),
        ),
        nextStep = NextStepDecision(
            NextStepFocus.KEEP_RHYTHM,
            "ON_TRACK",
            assessment,
            RuleCode.ON_TRACK,
            false,
        ),
    )

    @Test
    fun `合法洞察返回可保存的证据快照`() {
        val raw = """
            {"kind":"INSIGHT","text":"先按当前节奏观察。","insight":{"task":"NEXT_STEP","nextStepFocus":"KEEP_RHYTHM",
            "primary":{"title":"保持当前节奏","bodyMarkdown":"当前记录支持继续观察。\n\n- 暂不调整目标",
            "evidenceIds":["nutrition.avg_kcal_effective","review.rule_code"]},"alternatives":[]}}
        """.trimIndent()

        val result = AiInsightResponseProcessor.process(raw, AiInsightTask.NEXT_STEP, context)

        val validated = result as AiInsightResponseResult.Validated
        assertEquals("先按当前节奏观察。", validated.displayText)
        val stored = (AiStoredEnvelopeCodec.decode(validated.structuredJson) as AiStoredDecodeResult.Success).stored
        assertEquals(2, stored.evidence.size)
        assertEquals(listOf("nutrition.avg_kcal_effective", "review.rule_code"), stored.evidence.map { it.id })
    }

    @Test
    fun `固定任务返回错误焦点或普通回答时不保存模型原文`() {
        val wrongFocus = """
            {"kind":"INSIGHT","text":"先按当前节奏观察。","insight":{"task":"NEXT_STEP","nextStepFocus":"ACTIVITY",
            "primary":{"title":"保持当前节奏","bodyMarkdown":"当前记录支持继续观察。",
            "evidenceIds":["nutrition.avg_kcal_effective"]},"alternatives":[]}}
        """.trimIndent()
        val fixed = AiInsightResponseProcessor.process(wrongFocus, AiInsightTask.NEXT_STEP, context)
        assertTrue(fixed is AiInsightResponseResult.Fallback)

        val plain = """{"kind":"ANSWER","text":"我直接回答"}"""
        val nonInsight = AiInsightResponseProcessor.process(plain, AiInsightTask.NEXT_STEP, context)
        assertTrue(nonInsight is AiInsightResponseResult.Fallback)
        assertFalse(nonInsight.toString().contains("我直接回答"))
    }

    @Test
    fun `自由输入仍允许普通回答和记录草稿`() {
        val plain = """{"kind":"ANSWER","text":"我直接回答"}"""
        val result = AiInsightResponseProcessor.process(plain, null, context)
        val resultPlain = result as AiInsightResponseResult.Plain
        assertEquals("我直接回答", resultPlain.displayText)
        assertEquals(plain, resultPlain.rawContent)
    }

    @Test
    fun `页面路由字段和非 JSON 响应全部进入安全兜底`() {
        val routed = """
            {"kind":"INSIGHT","text":"打开回顾","destination":"REVIEW","insight":{"task":"NEXT_STEP",
            "nextStepFocus":"KEEP_RHYTHM","primary":{"title":"查看","bodyMarkdown":"现在查看。",
            "evidenceIds":["nutrition.avg_kcal_effective"]},"alternatives":[]}}
        """.trimIndent()
        assertTrue(
            AiInsightResponseProcessor.process(routed, AiInsightTask.NEXT_STEP, context) is AiInsightResponseResult.Fallback,
        )
        assertTrue(
            AiInsightResponseProcessor.process("不是 JSON", AiInsightTask.NEXT_STEP, context) is AiInsightResponseResult.Fallback,
        )
    }

    @Test
    fun `上下文范围只允许已知值并保留标准默认`() {
        assertEquals(AiContextScope.STANDARD.name, sanitizeAiContextScope(null))
        assertEquals(AiContextScope.STANDARD.name, sanitizeAiContextScope("UNKNOWN"))
        assertEquals(AiContextScope.GUIDED.name, sanitizeAiContextScope("GUIDED"))
        assertEquals(AiContextScope.DETAILED.name, sanitizeAiContextScope("DETAILED"))
    }

    @Test
    fun `没有本机数据时仍保存通用建议而不是校验失败提示`() {
        val noData = AiInsightContext(
            task = AiInsightTask.NEXT_STEP,
            asOfEpochDay = 100,
            facts = emptyList(),
            nextStep = null,
        )
        val raw = """
            {"kind":"INSIGHT","text":"先从容易做到的一步开始。","insight":{"task":"NEXT_STEP",
            "nextStepFocus":null,
            "primary":{"title":"先按自己的节奏开始","bodyMarkdown":"可以先准备一顿方便的正餐。",
            "evidenceIds":[]},"alternatives":[]}}
        """.trimIndent()

        val result = AiInsightResponseProcessor.process(raw, AiInsightTask.NEXT_STEP, noData)

        assertTrue(result is AiInsightResponseResult.Validated)
        val stored = AiStoredEnvelopeCodec.decode(
            (result as AiInsightResponseResult.Validated).structuredJson,
        ) as AiStoredDecodeResult.Success
        assertTrue(stored.stored.evidence.isEmpty())
    }
}
