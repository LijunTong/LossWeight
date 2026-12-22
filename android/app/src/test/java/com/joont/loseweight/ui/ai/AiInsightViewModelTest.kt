package com.joont.loseweight.ui.ai

import com.joont.loseweight.data.sanitizeAiContextScope
import com.joont.loseweight.domain.ai.AiContextScope
import com.joont.loseweight.domain.ai.AiEnvelopeParser
import com.joont.loseweight.domain.ai.AiEvidenceFact
import com.joont.loseweight.domain.ai.AiEvidenceKind
import com.joont.loseweight.domain.ai.AiInsightContext
import com.joont.loseweight.domain.ai.AiInsightContextBuilder
import com.joont.loseweight.domain.ai.AiInsightContextInput
import com.joont.loseweight.domain.ai.AiInsightResponseProcessor
import com.joont.loseweight.domain.ai.AiInsightResponseResult
import com.joont.loseweight.domain.ai.AiInsightTask
import com.joont.loseweight.domain.ai.AiMarkdownParseResult
import com.joont.loseweight.domain.ai.AiMarkdownSubset
import com.joont.loseweight.domain.ai.AiStoredEnvelopeCodec
import com.joont.loseweight.domain.ai.AiStoredDecodeResult
import com.joont.loseweight.domain.ai.NextStepDecision
import com.joont.loseweight.domain.ai.NextStepFocus
import com.joont.loseweight.domain.review.NutritionAssessment
import com.joont.loseweight.domain.review.RuleCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
    fun `固定任务返回错误焦点时降级通用建议而普通回答仍展示`() {
        val wrongFocus = """
            {"kind":"INSIGHT","text":"先按当前节奏观察。","insight":{"task":"NEXT_STEP","nextStepFocus":"ACTIVITY",
            "primary":{"title":"保持当前节奏","bodyMarkdown":"当前记录支持继续观察。",
            "evidenceIds":["nutrition.avg_kcal_effective"]},"alternatives":[]}}
        """.trimIndent()
        val fixed = AiInsightResponseProcessor.process(wrongFocus, AiInsightTask.NEXT_STEP, context)
        assertTrue(fixed is AiInsightResponseResult.Validated)
        val general = AiStoredEnvelopeCodec.decode(
            (fixed as AiInsightResponseResult.Validated).structuredJson,
        ) as AiStoredDecodeResult.Success
        assertTrue(general.stored.evidence.isEmpty())

        val plain = """{"kind":"ANSWER","text":"我直接回答"}"""
        val nonInsight = AiInsightResponseProcessor.process(plain, AiInsightTask.NEXT_STEP, context)
        assertTrue(nonInsight is AiInsightResponseResult.Plain)
        assertEquals("我直接回答", (nonInsight as AiInsightResponseResult.Plain).displayText)
    }

    @Test
    fun `自由输入仍允许普通回答和记录草稿`() {
        val plain = """{"kind":"ANSWER","text":"我直接回答"}"""
        val result = AiInsightResponseProcessor.process(plain, null, context)
        val resultPlain = result as AiInsightResponseResult.Plain
        assertEquals("我直接回答", resultPlain.displayText)
        assertEquals(plain, resultPlain.rawContent)
        assertFalse(resultPlain.requiresLocalData)
    }

    @Test
    fun `自由输入响应保留本机记录 key 与分析任务供应用判断`() {
        val clarification = """
            {"kind":"CLARIFICATION","key":"LOCAL_DATA_REQUIRED","task":"NEXT_STEP",
             "text":"需要结合你的本机记录继续分析。","clarification":"要发送本机摘要吗？"}
        """.trimIndent()

        val result = AiInsightResponseProcessor.process(clarification, null, context)

        assertTrue(result is AiInsightResponseResult.Plain)
        val plain = result as AiInsightResponseResult.Plain
        assertEquals(AiEnvelopeParser.LOCAL_DATA_REQUIRED_KEY, plain.clarificationKey)
        assertEquals(AiInsightTask.NEXT_STEP, plain.clarificationTask)
        assertEquals(clarification, plain.rawContent)
        assertTrue(plain.requiresLocalData)
    }

    @Test
    fun `只有结构化本机标记才生成消息内确认状态`() {
        val ordinary = AiInsightResponseResult.Plain("普通回答", "")
        assertEquals(
            null,
            pendingLocalAnalysisRequest(
                processed = ordinary,
                requestedTask = null,
                recoveredAsRecord = false,
                prompt = "需要个人记录吗",
                userMessageId = "u1",
                clarificationMessageId = "a1",
            ),
        )

        val local = AiInsightResponseResult.Plain(
            displayText = "需要结合你的本机记录继续分析。",
            rawContent = "",
            clarificationKey = AiEnvelopeParser.LOCAL_DATA_REQUIRED_KEY,
            clarificationTask = AiInsightTask.NEXT_STEP,
        )
        val pending = pendingLocalAnalysisRequest(
            processed = local,
            requestedTask = null,
            recoveredAsRecord = false,
            prompt = "你觉得我这几天的饮食习惯有什么需要改变的吗？",
            userMessageId = "u2",
            clarificationMessageId = "a2",
        )
        assertEquals("u2", pending?.userMessageId)
        assertEquals("a2", pending?.clarificationMessageId)
        assertEquals(AiInsightTask.NEXT_STEP, pending?.task)

        val missingTask = local.copy(clarificationTask = null)
        assertEquals(
            AiInsightTask.WEIGHT_TREND,
            pendingLocalAnalysisRequest(
                processed = missingTask,
                requestedTask = null,
                recoveredAsRecord = false,
                prompt = "最近体重趋势怎么样",
                userMessageId = "u3",
                clarificationMessageId = "a3",
            )?.task,
        )
    }

    @Test
    fun `确认后的固定任务再次索要本机记录时不再显示重复请求`() {
        val repeated = """
            {"kind":"CLARIFICATION","key":"LOCAL_DATA_REQUIRED","task":"NEXT_MEAL",
             "text":"这个问题需要结合你的本机记录继续分析。","clarification":"要发送本机摘要并继续分析吗？"}
        """.trimIndent()

        val result = AiInsightResponseProcessor.process(
            repeated,
            AiInsightTask.NEXT_MEAL,
            context,
        )

        assertTrue(result is AiInsightResponseResult.Fallback)
        assertTrue((result as AiInsightResponseResult.Fallback).displayText.contains("不需要再次发送本机记录"))
    }

    @Test
    fun `确认后没有本机数据时模型重复索要或只给承诺都回退为实际通用建议`() {
        val noData = AiInsightContext(
            task = AiInsightTask.NEXT_MEAL,
            asOfEpochDay = 100,
            facts = emptyList(),
            nextStep = null,
        )
        val responses = listOf(
            """{"kind":"CLARIFICATION","key":"LOCAL_DATA_REQUIRED","task":"NEXT_MEAL","text":"需要本机记录。","clarification":"再发送一次吗？"}""",
            """{"kind":"ANSWER","text":"当前没有今天的饮食记录，我先给你一个搭配思路。"}""",
            "不是 JSON",
        )

        responses.forEach { raw ->
            val result = AiInsightResponseProcessor.process(raw, AiInsightTask.NEXT_MEAL, noData)
            assertTrue(result is AiInsightResponseResult.Validated)
            val stored = AiStoredEnvelopeCodec.decode(
                (result as AiInsightResponseResult.Validated).structuredJson,
            ) as AiStoredDecodeResult.Success
            val insight = stored.stored.envelope.insight
            assertEquals(AiInsightTask.NEXT_MEAL, insight?.task)
            assertTrue(insight?.primary?.bodyMarkdown?.contains("蛋白质") == true)
            assertTrue(AiMarkdownSubset.parse(insight!!.primary.bodyMarkdown) is AiMarkdownParseResult.Success)
            assertTrue(stored.stored.evidence.isEmpty())
        }
    }

    @Test
    fun `复制洞察消息包含结构化标题正文并去掉Markdown符号`() {
        val entry = AiChatEntry(
            id = "a1",
            role = "assistant",
            text = "先看这条建议。",
            createdAtMillis = 1,
            envelope = com.joont.loseweight.domain.ai.AiEnvelope(
                kind = com.joont.loseweight.domain.ai.AiResponseKind.INSIGHT,
                text = "先看这条建议。",
                insight = com.joont.loseweight.domain.ai.AiInsight(
                    task = AiInsightTask.NEXT_STEP,
                    primary = com.joont.loseweight.domain.ai.AiInsightSuggestion(
                        title = "先做一件小事",
                        bodyMarkdown = "- **先记下一顿正餐**",
                        evidenceIds = emptyList(),
                    ),
                ),
            ),
        )

        val copied = aiMessageCopyText(entry, java.time.LocalDate.of(2026, 12, 22))

        assertTrue(copied.contains("先看这条建议。"))
        assertTrue(copied.contains("先做一件小事"))
        assertTrue(copied.contains("先记下一顿正餐"))
        assertFalse(copied.contains("**"))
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
    fun `上下文范围只允许已知值并默认详细摘要`() {
        assertEquals(AiContextScope.DETAILED.name, sanitizeAiContextScope(null))
        assertEquals(AiContextScope.DETAILED.name, sanitizeAiContextScope("UNKNOWN"))
        assertEquals(AiContextScope.DETAILED.name, sanitizeAiContextScope("GUIDED"))
        assertEquals(AiContextScope.STANDARD.name, sanitizeAiContextScope("STANDARD"))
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

    @Test
    fun `记录晚餐后协议外字段和可核对数值仍能生成下一餐建议`() {
        val today = java.time.LocalDate.of(2026, 2, 14)
        val afterDinner = AiInsightContextBuilder.build(
            AiInsightContextInput(
                plan = com.joont.loseweight.domain.ai.AiInsightPlanFacts(
                    targetKcal = 1500,
                    proteinG = 83,
                    fatG = 43,
                    carbsG = 205,
                    startEpochDay = today.toEpochDay() - 20,
                    reviewDue = false,
                ),
                today = com.joont.loseweight.domain.ai.AiInsightTodayFacts(
                    consumedKcal = 1050,
                    proteinG = 48.0,
                    recordedMeals = setOf(
                        com.joont.loseweight.domain.model.MealType.BREAKFAST,
                        com.joont.loseweight.domain.model.MealType.DINNER,
                    ),
                ),
            ),
            AiInsightTask.NEXT_MEAL,
            today,
        )
        val raw = """
            {"kind":"INSIGHT","text":"晚餐记录好后，下一餐可以轻一点。",
            "confidence":"high",
            "insight":{"task":"NEXT_MEAL","confidence":"high",
            "primary":{"title":"下一餐留出简单空间","servingSuggestion":"一份主食加蛋白质",
            "bodyMarkdown":"今天还剩 450 kcal，可以从方便准备的组合里选。",
            "evidenceIds":["today.remaining.kcal"]},
            "alternatives":[]}}
        """.trimIndent()

        val result = AiInsightResponseProcessor.process(raw, AiInsightTask.NEXT_MEAL, afterDinner)

        val validated = result as AiInsightResponseResult.Validated
        val stored = AiStoredEnvelopeCodec.decode(validated.structuredJson) as AiStoredDecodeResult.Success
        assertEquals("下一餐留出简单空间", stored.stored.envelope.insight!!.primary.title)
        assertEquals(listOf("today.remaining.kcal"), stored.stored.evidence.map { it.id })
    }

    @Test
    fun `记录晚餐后无法核对的数值降级为通用建议而不是整条拒绝`() {
        val today = java.time.LocalDate.of(2026, 2, 14)
        val afterDinner = AiInsightContextBuilder.build(
            AiInsightContextInput(
                plan = com.joont.loseweight.domain.ai.AiInsightPlanFacts(
                    1500, 83, 43, 205, today.toEpochDay() - 20, false,
                ),
                today = com.joont.loseweight.domain.ai.AiInsightTodayFacts(
                    consumedKcal = 1050, proteinG = 48.0, recordedMeals = setOf(com.joont.loseweight.domain.model.MealType.DINNER),
                ),
            ),
            AiInsightTask.NEXT_MEAL,
            today,
        )
        val raw = """
            {"kind":"INSIGHT","text":"晚餐已经记下来。","insight":{"task":"NEXT_MEAL",
            "primary":{"title":"下一餐选简单组合","bodyMarkdown":"下一餐可以选约 500 kcal 的搭配。",
            "evidenceIds":["today.remaining.kcal"]},"alternatives":[]}}
        """.trimIndent()

        val result = AiInsightResponseProcessor.process(raw, AiInsightTask.NEXT_MEAL, afterDinner)

        val validated = result as AiInsightResponseResult.Validated
        val stored = AiStoredEnvelopeCodec.decode(validated.structuredJson) as AiStoredDecodeResult.Success
        assertTrue(stored.stored.evidence.isEmpty())
        assertEquals("AI_VALIDATION_DEGRADED", validated.diagnosticCode)
        assertEquals("NUMERIC_CLAIM", validated.diagnosticDetail)
    }

    @Test
    fun `无法解析回复时返回稳定诊断码和静态原因`() {
        val result = AiInsightResponseProcessor.process(
            "不是 JSON",
            AiInsightTask.NEXT_STEP,
            context,
        )

        val fallback = result as AiInsightResponseResult.Fallback
        assertEquals("AI_RESPONSE_PARSE_FAILED", fallback.diagnosticCode)
        assertEquals("AI 返回的不是有效 JSON", fallback.diagnosticDetail)
    }

    @Test
    fun `普通问题返回未知类型但正文可读时显示普通消息`() {
        val raw = """
            {"type":"ANSWER","text":"咖啡不能直接燃烧脂肪，关键还是总热量和添加糖。"}
        """.trimIndent()

        val result = AiInsightResponseProcessor.process(raw, null, null)

        val plain = result as AiInsightResponseResult.Plain
        assertEquals("咖啡不能直接燃烧脂肪，关键还是总热量和添加糖。", plain.displayText)
        assertEquals("AI_RESPONSE_PARSE_FAILED", plain.diagnosticCode)
        assertEquals("未知的 AI 返回类型", plain.diagnosticDetail)
    }

    @Test
    fun `下一餐缺少 insight 包装时按扁平结构生成建议卡`() {
        val raw = """
            {"kind":"INSIGHT","text":"下一餐可以安排得简单一点。","task":"NEXT_MEAL",
            "primary":{"title":"选一份方便的组合","bodyMarkdown":"优先选一份蛋白质和一份主食。",
            "evidenceIds":["nutrition.avg_kcal_effective"]},"alternatives":[]}
        """.trimIndent()

        val result = AiInsightResponseProcessor.process(
            raw,
            AiInsightTask.NEXT_MEAL,
            context.copy(task = AiInsightTask.NEXT_MEAL),
        )

        val validated = result as AiInsightResponseResult.Validated
        val stored = AiStoredEnvelopeCodec.decode(validated.structuredJson) as AiStoredDecodeResult.Success
        assertEquals("选一份方便的组合", stored.stored.envelope.insight!!.primary.title)
    }

    @Test
    fun `下一餐只有可读文本时显示普通消息而不是整条兜底`() {
        val raw = """{"kind":"INSIGHT","text":"下一餐可以选清淡、方便的一份组合。"}"""

        val result = AiInsightResponseProcessor.process(
            raw,
            AiInsightTask.NEXT_MEAL,
            context.copy(task = AiInsightTask.NEXT_MEAL),
        )

        val plain = result as AiInsightResponseResult.Plain
        assertEquals("下一餐可以选清淡、方便的一份组合。", plain.displayText)
        assertEquals("AI_RESPONSE_PARSE_FAILED", plain.diagnosticCode)
        assertEquals("缺少 AI 总结", plain.diagnosticDetail)
    }

    @Test
    fun `普通问题返回纯文本时直接展示并视为正常回答`() {
        val raw = "你好，我可以帮你记录饮食和运动，也可以一起聊减脂计划。"

        val result = AiInsightResponseProcessor.process(
            raw = raw,
            requestedTask = null,
            context = null,
            allowPlainText = true,
        )

        val plain = result as AiInsightResponseResult.Plain
        assertEquals(raw, plain.displayText)
        assertEquals("", plain.rawContent)
        assertNull(plain.diagnosticCode)
    }

    @Test
    fun `关闭纯文本兼容时记录请求仍整条兜底`() {
        val result = AiInsightResponseProcessor.process(
            raw = "好的，已经帮你记下了。",
            requestedTask = null,
            context = null,
            allowPlainText = false,
        )

        val fallback = result as AiInsightResponseResult.Fallback
        assertEquals("AI_RESPONSE_PARSE_FAILED", fallback.diagnosticCode)
        assertEquals("AI 返回的不是有效 JSON", fallback.diagnosticDetail)
    }

    @Test
    fun `普通问题返回损坏的 JSON 时仍然兜底`() {
        val result = AiInsightResponseProcessor.process(
            raw = """{"text":"说到一半""",
            requestedTask = null,
            context = null,
            allowPlainText = true,
        )

        val fallback = result as AiInsightResponseResult.Fallback
        assertEquals("AI_RESPONSE_PARSE_FAILED", fallback.diagnosticCode)
        assertEquals("AI 返回的不是有效 JSON", fallback.diagnosticDetail)
    }
}
