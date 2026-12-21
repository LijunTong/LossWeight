package com.joont.loseweight.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiInsightParserTest {
    @Test
    fun `解析带正文列表和备选的 INSIGHT`() {
        val raw = """
            {
              "kind":"INSIGHT",
              "text":"我先按本机记录和现有规则汇总。",
              "insight":{
                "task":"WEIGHT_TREND",
                "primary":{
                  "title":"目前更适合继续观察",
                  "bodyMarkdown":"现有称重次数和变化还不足以确认平台期。\n\n- 先按原来的节奏记录\n- 后续有新的称重后再判断",
                  "evidenceIds":["weight.weigh_ins_14","weight.change_7d.kg"],
                  "foodCandidateId":null
                },
                "alternatives":[{
                  "title":"先确认记录",
                  "bodyMarkdown":"先确认近期称重是否遗漏。\n\n- 不急着调整目标",
                  "evidenceIds":["weight.trend.sufficient"],
                  "foodCandidateId":null
                }]
              }
            }
        """.trimIndent()

        val result = AiEnvelopeParser.parse(raw)

        assertTrue(result.toString(), result is AiParseResult.Success)
        val envelope = (result as AiParseResult.Success).envelope
        assertEquals(AiResponseKind.INSIGHT, envelope.kind)
        val insight = envelope.insight!!
        assertEquals(AiInsightTask.WEIGHT_TREND, insight.task)
        assertEquals("目前更适合继续观察", insight.primary.title)
        assertTrue(insight.primary.bodyMarkdown.contains("- 先按原来的节奏记录"))
        assertEquals(1, insight.alternatives.size)
    }

    @Test
    fun `兼容 kind 为 INSIGHT 但缺少 insight 包装的扁平结构`() {
        val raw = """
            {"kind":"INSIGHT","text":"下一餐可以安排得简单一点。","task":"NEXT_MEAL",
            "primary":{"title":"选一份方便的组合","bodyMarkdown":"优先选一份蛋白质和一份主食。",
            "evidenceIds":[]},"alternatives":[]}
        """.trimIndent()

        val result = AiEnvelopeParser.parse(raw, AiInsightTask.NEXT_MEAL)

        val envelope = (result as AiParseResult.Success).envelope
        assertEquals(AiResponseKind.INSIGHT, envelope.kind)
        assertEquals(AiInsightTask.NEXT_MEAL, envelope.insight!!.task)
        assertEquals("选一份方便的组合", envelope.insight!!.primary.title)
    }

    @Test
    fun `兼容根级 title 与 bodyMarkdown 的下一餐回答`() {
        val raw = """
            {"kind":"INSIGHT","text":"下一餐可以这样安排。","title":"简单吃一顿",
            "bodyMarkdown":"选一份方便的蛋白质，再配一份主食。","evidenceIds":[]}
        """.trimIndent()

        val envelope = (AiEnvelopeParser.parse(raw, AiInsightTask.NEXT_MEAL) as AiParseResult.Success).envelope

        assertEquals(AiInsightTask.NEXT_MEAL, envelope.insight!!.task)
        assertEquals("简单吃一顿", envelope.insight!!.primary.title)
    }

    @Test
    fun `拒绝空主建议和未知任务但忽略无效备选`() {
        assertFailure(
            """{"kind":"INSIGHT","text":"x","insight":{"task":"WEIGHT_TREND","primary":{},"alternatives":[]}}""",
        )
        assertFailure(
            """{"kind":"INSIGHT","text":"x","insight":{"task":"UNKNOWN","primary":{"title":"x","bodyMarkdown":"x","evidenceIds":["a"]},"alternatives":[]}}""",
        )
        val parsed = AiEnvelopeParser.parse(
            """{"kind":"INSIGHT","text":"x","insight":{"task":"WEIGHT_TREND","primary":{"title":"x","bodyMarkdown":"x","evidenceIds":["a"]},"alternatives":[{},{},{}]}}""",
        )
        assertTrue((parsed as AiParseResult.Success).envelope.insight!!.alternatives.isEmpty())
    }

    @Test
    fun `兼容普通附加字段和旧 detail 字段`() {
        val detail = """
            {"kind":"INSIGHT","text":"先继续记录。","confidence":"high",
            "insight":{"task":"WEIGHT_TREND","confidence":"high",
            "primary":{"title":"继续观察","detail":"旧字段","evidenceIds":["a"]},"alternatives":[]}}
        """.trimIndent()
        val parsed = AiEnvelopeParser.parse(detail) as AiParseResult.Success
        assertEquals("旧字段", parsed.envelope.insight!!.primary.bodyMarkdown)
    }

    @Test
    fun `继续拒绝任何页面路由和动作字段`() {
        listOf(
            """{"kind":"INSIGHT","text":"x","insight":{"task":"WEIGHT_TREND","primary":{"title":"x","bodyMarkdown":"x","evidenceIds":["a"],"action":{"type":"OPEN_REVIEW"}},"alternatives":[]}}""",
            """{"kind":"INSIGHT","text":"x","destination":"REVIEW","insight":{"task":"WEIGHT_TREND","primary":{"title":"x","bodyMarkdown":"x","evidenceIds":["a"]},"alternatives":[]}}""",
            """{"kind":"INSIGHT","text":"x","insight":{"task":"WEIGHT_TREND","primary":{"title":"x","bodyMarkdown":"x","evidenceIds":["a"],"route":"trend"},"alternatives":[]}}""",
            """{"kind":"INSIGHT","text":"x","insight":{"task":"WEIGHT_TREND","primary":{"title":"x","bodyMarkdown":"x","evidenceIds":["a"],"url":"https://example.com"},"alternatives":[]}}""",
        ).forEach(::assertFailure)
    }

    @Test
    fun `只有下一餐可以携带候选食物编号`() {
        val valid = """
            {"kind":"INSIGHT","text":"x","insight":{"task":"NEXT_MEAL",
            "primary":{"title":"先从本机食物里选","bodyMarkdown":"打开草稿后再决定。","evidenceIds":["a"],"foodCandidateId":"c1"},
            "alternatives":[]}}
        """.trimIndent()
        val insight = ((AiEnvelopeParser.parse(valid) as AiParseResult.Success).envelope).insight!!
        assertEquals("c1", insight.primary.foodCandidateId)

        val normalized = AiEnvelopeParser.parse(valid.replace("NEXT_MEAL", "WEIGHT_TREND"))
        assertEquals(null, (normalized as AiParseResult.Success).envelope.insight!!.primary.foodCandidateId)
    }

    @Test
    fun `未知焦点和非下一步焦点归一为空而不拒绝可用正文`() {
        val valid = """
            {"kind":"INSIGHT","text":"x","insight":{"task":"NEXT_STEP","nextStepFocus":"TRACKING",
            "primary":{"title":"先补一项记录","bodyMarkdown":"先记录今天的一餐。","evidenceIds":["a"]},
            "alternatives":[]}}
        """.trimIndent()
        val insight = ((AiEnvelopeParser.parse(valid) as AiParseResult.Success).envelope).insight!!
        assertEquals(NextStepFocus.TRACKING, insight.nextStepFocus)

        val unknown = AiEnvelopeParser.parse(valid.replace("TRACKING", "CHANGE_TARGET"))
        assertEquals(null, (unknown as AiParseResult.Success).envelope.insight!!.nextStepFocus)
        val nonNextStep = AiEnvelopeParser.parse(valid.replace("NEXT_STEP", "WEIGHT_TREND"))
        assertEquals(null, (nonNextStep as AiParseResult.Success).envelope.insight!!.nextStepFocus)
        assertTrue(
            AiEnvelopeParser.parse(
                """{"kind":"INSIGHT","text":"x","insight":{"task":"WEIGHT_TREND",
                "primary":{"title":"x","bodyMarkdown":"x","evidenceIds":["a"]},"alternatives":[]}}""",
            ) is AiParseResult.Success,
        )
        assertTrue(
            AiEnvelopeParser.parse(valid.replace("\"nextStepFocus\":\"TRACKING\",", "")) is AiParseResult.Success,
        )
    }

    @Test
    fun `没有本地数据时允许空事实数组且缺失事实字段按空数组兼容`() {
        val emptyEvidence = """
            {"kind":"INSIGHT","text":"先从容易做到的一步开始。","insight":{"task":"NEXT_STEP",
            "nextStepFocus":"TRACKING",
            "primary":{"title":"先按自己的节奏开始","bodyMarkdown":"可以先准备一顿方便的正餐。","evidenceIds":[]},
            "alternatives":[]}}
        """.trimIndent()
        assertTrue(AiEnvelopeParser.parse(emptyEvidence) is AiParseResult.Success)

        val omitted = AiEnvelopeParser.parse(
            """
                {"kind":"INSIGHT","text":"先从容易做到的一步开始。","insight":{"task":"NEXT_STEP",
                "nextStepFocus":"TRACKING",
                "primary":{"title":"先按自己的节奏开始","bodyMarkdown":"可以先准备一顿方便的正餐。"},
                "alternatives":[]}}
            """.trimIndent(),
        )
        assertTrue(omitted is AiParseResult.Success)
        assertTrue((omitted as AiParseResult.Success).envelope.insight!!.primary.evidenceIds.isEmpty())
    }

    private fun assertFailure(raw: String) {
        assertTrue(raw, AiEnvelopeParser.parse(raw) is AiParseResult.Failure)
    }
}
