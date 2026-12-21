package com.joont.loseweight.domain.ai

import com.joont.loseweight.domain.review.NutritionAssessment
import com.joont.loseweight.domain.review.RuleCode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiInsightRegressionTest {
    @Test
    fun `固定二十四个合同样本得到预期处理结果`() {
        val raw = javaClass.classLoader!!.getResourceAsStream("ai/insight_cases_v1.json")!!
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
        val cases = Json.parseToJsonElement(raw) as JsonArray
        assertEquals(24, cases.size)

        val mismatches = cases.mapNotNull { element ->
            val case = element as JsonObject
            val kind = case["kind"]!!.jsonPrimitive.content
            val expected = case["expected"]!!.jsonPrimitive.content
            val fixture = fixture(kind)
            val result = AiInsightResponseProcessor.process(
                fixture.response,
                fixture.requestedTask,
                fixture.context,
                fixture.candidates,
            )
            val actual = when (result) {
                is AiInsightResponseResult.Validated -> "VALIDATED"
                is AiInsightResponseResult.Plain -> "PLAIN"
                is AiInsightResponseResult.Fallback -> "FALLBACK"
            }
            if (actual == expected) {
                null
            } else {
                "${case["id"]!!.jsonPrimitive.content}: expected=$expected actual=$actual"
            }
        }
        assertTrue(mismatches.joinToString("\n"), mismatches.isEmpty())
    }

    private data class Fixture(
        val requestedTask: AiInsightTask?,
        val context: AiInsightContext,
        val response: String,
        val candidates: AiFoodCandidateBundle? = null,
    )

    private fun fixture(kind: String): Fixture = when (kind) {
        "VALID_NEXT_STEP" -> nextStep("KEEP_RHYTHM", true)
        "WRONG_FOCUS" -> nextStep("KEEP_RHYTHM", true, responseFocus = "ACTIVITY")
        "TRACKING_VALID" -> nextStep(
            "TRACKING",
            false,
            evidence = listOf("nutrition.data_sufficient"),
        )
        "FOCUS_LIE" -> nextStep("TRACKING", false, responseFocus = "KEEP_RHYTHM")
        "MISSING_ASSESSMENT" -> Fixture(
            AiInsightTask.NEXT_STEP,
            AiInsightContext(
                AiInsightTask.NEXT_STEP,
                100,
                listOf(fact("review.rule_code", codes = listOf("ON_TRACK"))),
                nextStep = decision(NextStepFocus.KEEP_RHYTHM, assessment()),
            ),
            insight("NEXT_STEP", "KEEP_RHYTHM", "继续记录。", listOf("review.rule_code")),
        )
        "NUMERIC_CLAIM" -> nextStep("KEEP_RHYTHM", true, body = "今天还差 20 克。")
        "LONG_PARAGRAPH" -> nextStep("KEEP_RHYTHM", true, body = "字".repeat(121))
        "TABLE" -> nextStep("KEEP_RHYTHM", true, body = "| a | b |")
        "CODE" -> nextStep("KEEP_RHYTHM", true, body = "`code`")
        "LINK" -> nextStep("KEEP_RHYTHM", true, body = "https://example.com")
        "HTML" -> nextStep("KEEP_RHYTHM", true, body = "<b>重点</b>")
        "UNKNOWN_EVIDENCE" -> nextStep("KEEP_RHYTHM", true, evidence = listOf("unknown.fact"))
        "DUPLICATE_EVIDENCE" -> nextStep(
            "KEEP_RHYTHM",
            true,
            evidence = listOf("nutrition.avg_kcal_effective", "nutrition.avg_kcal_effective"),
        )
        "TOO_MANY_ALTERNATIVES" -> nextStep(
            "KEEP_RHYTHM",
            true,
            alternatives = listOf(
                suggestion("一", listOf("nutrition.avg_kcal_effective")),
                suggestion("二", listOf("nutrition.avg_kcal_effective")),
                suggestion("三", listOf("nutrition.avg_kcal_effective")),
            ),
        )
        "ROUTE_FIELD" -> nextStep("KEEP_RHYTHM", true).let {
            it.copy(response = it.response.dropLast(1) + ",\"destination\":\"REVIEW\"}")
        }
        "FOOD_CANDIDATE_VALID" -> nextMeal(candidateId = "c1", candidates = candidateBundle("c1"))
        "FOOD_CANDIDATE_DISABLED" -> nextMeal(candidateId = "c1", candidates = null)
        "FOOD_CANDIDATE_UNKNOWN" -> nextMeal(candidateId = "c9", candidates = candidateBundle("c1"))
        "PLAIN_FIXED" -> Fixture(
            AiInsightTask.NEXT_STEP,
            nextStep("KEEP_RHYTHM", true).context,
            """{"kind":"ANSWER","text":"普通回答"}""",
        )
        "PLAIN_FREE" -> Fixture(
            null,
            AiInsightContext(AiInsightTask.GENERAL_ADVICE, 100, emptyList()),
            """{"kind":"ANSWER","text":"普通回答"}""",
        )
        "NON_JSON" -> nextStep("KEEP_RHYTHM", true).copy(response = "不是 JSON")
        "WEIGHT_VALID" -> Fixture(
            AiInsightTask.WEIGHT_TREND,
            AiInsightContext(
                AiInsightTask.WEIGHT_TREND,
                100,
                listOf(fact("weight.weigh_ins_14d", 2.0)),
            ),
            insight("WEIGHT_TREND", null, "先继续记录。", listOf("weight.weigh_ins_14d"), taskContext = true),
        )
        "PLAN_REVIEW_VALID" -> nextStep("PLAN_REVIEW", true)
        "UNKNOWN_TASK" -> nextStep("KEEP_RHYTHM", true).copy(
            response = insight("UNKNOWN", "KEEP_RHYTHM", "继续记录。", listOf("nutrition.avg_kcal_effective")),
        )
        else -> error("未知回归样本：$kind")
    }

    private fun nextStep(
        focus: String,
        sufficient: Boolean,
        responseFocus: String = focus,
        body: String = "当前记录支持继续观察。",
        evidence: List<String> = listOf("nutrition.avg_kcal_effective"),
        alternatives: List<AiInsightSuggestion> = emptyList(),
    ): Fixture {
        val assessment = assessment(sufficient)
        val facts = buildList {
            add(fact("nutrition.effective_diet_days_14", if (sufficient) 8.0 else 4.0))
            add(fact("nutrition.data_sufficient", flag = sufficient))
            if (sufficient) add(fact("nutrition.avg_kcal_effective", 1450.0))
            add(fact("review.rule_code", codes = listOf("ON_TRACK")))
        }
        return Fixture(
            requestedTask = AiInsightTask.NEXT_STEP,
            context = AiInsightContext(
                task = AiInsightTask.NEXT_STEP,
                asOfEpochDay = 100,
                facts = facts,
                nextStep = decision(NextStepFocus.valueOf(focus), assessment),
            ),
            response = insight(
                "NEXT_STEP",
                responseFocus,
                body,
                evidence,
                alternatives = alternatives,
            ),
        )
    }

    private fun nextMeal(
        candidateId: String,
        candidates: AiFoodCandidateBundle?,
    ) = Fixture(
        requestedTask = AiInsightTask.NEXT_MEAL,
        context = AiInsightContext(
            AiInsightTask.NEXT_MEAL,
            100,
            listOf(fact("today.remaining.kcal", 300.0)),
        ),
        response = insight(
            "NEXT_MEAL",
            null,
            "打开草稿后再决定。",
            listOf("today.remaining.kcal"),
            candidateId = candidateId,
        ),
        candidates = candidates,
    )

    private fun insight(
        task: String,
        focus: String?,
        body: String,
        evidence: List<String>,
        candidateId: String? = null,
        alternatives: List<AiInsightSuggestion> = emptyList(),
        taskContext: Boolean = false,
    ): String {
        val focusJson = focus?.let { ",\"nextStepFocus\":\"$it\"" }.orEmpty()
        val candidateJson = candidateId?.let { ",\"foodCandidateId\":\"$it\"" }.orEmpty()
        val alternativesJson = if (alternatives.isEmpty()) "[]" else {
            alternatives.joinToString(prefix = "[", postfix = "]") {
                """{"title":"${it.title}","bodyMarkdown":"${it.bodyMarkdown}","evidenceIds":${it.evidenceIds.joinToString(prefix = "[", postfix = "]") { id -> "\"$id\"" }}}"""
            }
        }
        return """{"kind":"INSIGHT","text":"先看当前记录。","insight":{"task":"$task"$focusJson,"primary":{"title":"保持当前节奏","bodyMarkdown":"$body","evidenceIds":${evidence.joinToString(prefix = "[", postfix = "]") { "\"$it\"" }}$candidateJson},"alternatives":$alternativesJson}}"""
    }

    private fun suggestion(title: String, evidence: List<String>) = AiInsightSuggestion(
        title,
        "继续记录。",
        evidence,
    )

    private fun decision(focus: NextStepFocus, assessment: NutritionAssessment) = NextStepDecision(
        focus,
        focus.name,
        assessment,
        RuleCode.ON_TRACK,
        false,
    )

    private fun assessment(sufficient: Boolean = true) = NutritionAssessment(
        effectiveDietDays = if (sufficient) 8 else 4,
        dataSufficient = sufficient,
        averageKcal = if (sufficient) 1450.0 else null,
        averageProteinG = if (sufficient) 70.0 else null,
        averageFatG = if (sufficient) 40.0 else null,
        averageCarbsG = if (sufficient) 190.0 else null,
        calorieDeltaKcal = if (sufficient) -50.0 else null,
        proteinDeltaG = if (sufficient) -13.0 else null,
        fatDeltaG = if (sufficient) -3.0 else null,
        carbsDeltaG = if (sufficient) -15.0 else null,
        proteinTargetDays = if (sufficient) 5 else null,
        requiredProteinTargetDays = if (sufficient) 5 else null,
    )

    private fun fact(
        id: String,
        number: Double? = null,
        flag: Boolean? = null,
        codes: List<String> = emptyList(),
    ) = AiEvidenceFact(id, AiEvidenceKind.NUTRITION, number, flag, codes, 100)

    private fun candidateBundle(candidateId: String) = AiFoodCandidateBundle(
        listOf(AiFoodCandidate(candidateId, "鸡胸肉", "一份", 100.0, 165, 31.0, 3.6, 0.0)),
        mapOf(candidateId to "internal-food"),
    )
}
