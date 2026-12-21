package com.joont.loseweight.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiInsightValidatorTest {
    private val fact = AiEvidenceFact(
        id = "nutrition.avg_kcal_effective",
        kind = AiEvidenceKind.NUTRITION,
        numberValue = 1450.0,
        observedEpochDay = 100,
    )
    private val reviewFact = AiEvidenceFact(
        id = "review.rule_code",
        kind = AiEvidenceKind.REVIEW,
        codes = listOf("ON_TRACK"),
        observedEpochDay = 100,
    )
    private val effectiveFact = AiEvidenceFact(
        id = "nutrition.effective_diet_days_14",
        kind = AiEvidenceKind.NUTRITION,
        numberValue = 8.0,
        observedEpochDay = 100,
    )
    private val sufficientFact = AiEvidenceFact(
        id = "nutrition.data_sufficient",
        kind = AiEvidenceKind.NUTRITION,
        flagValue = true,
        observedEpochDay = 100,
    )
    private val context = AiInsightContext(
        task = AiInsightTask.NEXT_STEP,
        asOfEpochDay = 100,
        facts = listOf(effectiveFact, sufficientFact, fact, reviewFact),
        nextStep = NextStepDecision(
            focus = NextStepFocus.KEEP_RHYTHM,
            reasonCode = "ON_TRACK",
            assessment = com.joont.loseweight.domain.review.NutritionAssessment(
                effectiveDietDays = 8,
                dataSufficient = true,
                averageKcal = 1450.0,
                averageProteinG = 70.0,
                averageFatG = 40.0,
                averageCarbsG = 190.0,
                calorieDeltaKcal = -50.0,
                proteinDeltaG = -13.0,
                fatDeltaG = -3.0,
                carbsDeltaG = -15.0,
                proteinTargetDays = 5,
                requiredProteinTargetDays = 5,
            ),
            reviewRuleCode = com.joont.loseweight.domain.review.RuleCode.ON_TRACK,
            planProposalExists = false,
        ),
    )

    @Test
    fun `合法下一步总结只返回实际引用证据`() {
        val result = AiInsightValidator.validate(
            envelope = envelope(
                task = AiInsightTask.NEXT_STEP,
                focus = NextStepFocus.KEEP_RHYTHM,
                evidenceIds = listOf("nutrition.avg_kcal_effective"),
            ),
            requestedTask = AiInsightTask.NEXT_STEP,
            context = context,
            capabilities = AiInsightCapabilities(emptySet()),
        )
        val valid = result as AiInsightValidationResult.Valid
        assertEquals(listOf(fact), valid.evidence)
        assertEquals(NextStepFocus.KEEP_RHYTHM, valid.insight.nextStepFocus)
    }

    @Test
    fun `任务不一致或未知重复证据均拒绝`() {
        val base = envelope(
            task = AiInsightTask.NEXT_STEP,
            focus = NextStepFocus.KEEP_RHYTHM,
            evidenceIds = listOf("nutrition.avg_kcal_effective"),
        )
        assertRejected(
            AiInsightValidator.validate(
                base,
                AiInsightTask.WEIGHT_TREND,
                context,
                AiInsightCapabilities(emptySet()),
            ),
            AiInsightRejectCode.TASK_MISMATCH,
        )
        assertRejected(
            validate(base.copy(insight = base.insight!!.copy(
                primary = base.insight.primary.copy(evidenceIds = listOf("unknown.fact")),
            ))),
            AiInsightRejectCode.UNKNOWN_EVIDENCE,
        )
        assertRejected(
            validate(base.copy(insight = base.insight!!.copy(
                primary = base.insight.primary.copy(
                    evidenceIds = listOf("nutrition.avg_kcal_effective", "nutrition.avg_kcal_effective"),
                ),
            ))),
            AiInsightRejectCode.DUPLICATE_EVIDENCE,
        )
    }

    @Test
    fun `自由输入可以没有指定任务但任务仍由模型选择`() {
        val result = AiInsightValidator.validate(
            envelope(
                task = AiInsightTask.NEXT_STEP,
                focus = NextStepFocus.KEEP_RHYTHM,
                evidenceIds = listOf("review.rule_code"),
            ),
            requestedTask = null,
            context = context,
            capabilities = AiInsightCapabilities(emptySet()),
        )
        assertTrue(result is AiInsightValidationResult.Valid)
    }

    @Test
    fun `正文写数字和超长字段拒绝`() {
        val base = envelope(
            task = AiInsightTask.NEXT_STEP,
            focus = NextStepFocus.KEEP_RHYTHM,
            evidenceIds = listOf("nutrition.avg_kcal_effective"),
        )
        assertRejected(
            validate(base.copy(text = "今天吃了 1500 千卡。")),
            AiInsightRejectCode.NUMERIC_CLAIM,
        )
        assertRejected(
            validate(base.copy(insight = base.insight!!.copy(
                primary = base.insight.primary.copy(bodyMarkdown = "蛋白质还差 15 克。"),
            ))),
            AiInsightRejectCode.NUMERIC_CLAIM,
        )
        assertRejected(
            validate(base.copy(text = "字".repeat(61))),
            AiInsightRejectCode.LEAD_TOO_LONG,
        )
        assertRejected(
            validate(base.copy(insight = base.insight!!.copy(
                primary = base.insight.primary.copy(title = "字".repeat(33)),
            ))),
            AiInsightRejectCode.TITLE_TOO_LONG,
        )
        assertRejected(
            validate(base.copy(insight = base.insight!!.copy(
                primary = base.insight.primary.copy(bodyMarkdown = "字".repeat(321)),
            ))),
            AiInsightRejectCode.BODY_TOO_LONG,
        )
    }

    @Test
    fun `下一步焦点必须与本地决策一致且不能省略评估`() {
        val base = envelope(
            task = AiInsightTask.NEXT_STEP,
            focus = NextStepFocus.KEEP_RHYTHM,
            evidenceIds = listOf("nutrition.avg_kcal_effective"),
        )
        assertRejected(
            validate(base.copy(insight = base.insight!!.copy(nextStepFocus = NextStepFocus.ACTIVITY))),
            AiInsightRejectCode.FOCUS_MISMATCH,
        )
        val noAssessmentContext = context.copy(
            facts = listOf(reviewFact),
            nextStep = context.nextStep,
        )
        assertRejected(
            AiInsightValidator.validate(
                base,
                AiInsightTask.NEXT_STEP,
                noAssessmentContext,
                AiInsightCapabilities(emptySet()),
            ),
            AiInsightRejectCode.MISSING_ASSESSMENT,
        )
    }

    @Test
    fun `候选食物只在下一餐且属于本次能力时合法`() {
        val mealContext = AiInsightContext(
            task = AiInsightTask.NEXT_MEAL,
            asOfEpochDay = 100,
            facts = listOf(fact),
        )
        val meal = AiInsight(
            task = AiInsightTask.NEXT_MEAL,
            primary = AiInsightSuggestion(
                title = "先从本机食物里选",
                bodyMarkdown = "打开草稿后再决定。",
                evidenceIds = listOf("nutrition.avg_kcal_effective"),
                foodCandidateId = "c1",
            ),
        )
        val mealEnvelope = AiEnvelope(AiResponseKind.INSIGHT, "我先整理一下。", insight = meal)
        assertTrue(
            AiInsightValidator.validate(
                mealEnvelope,
                AiInsightTask.NEXT_MEAL,
                mealContext,
                AiInsightCapabilities(setOf("c1")),
            ) is AiInsightValidationResult.Valid,
        )
        assertRejected(
            AiInsightValidator.validate(
                mealEnvelope,
                AiInsightTask.NEXT_MEAL,
                mealContext,
                AiInsightCapabilities(setOf("c2")),
            ),
            AiInsightRejectCode.UNKNOWN_CANDIDATE,
        )
    }

    @Test
    fun `没有本机记录时允许不引用事实的通用建议`() {
        val noDataContext = AiInsightContext(
            task = AiInsightTask.NEXT_STEP,
            asOfEpochDay = 100,
            facts = emptyList(),
            nextStep = null,
        )
        val general = AiEnvelope(
            kind = AiResponseKind.INSIGHT,
            text = "先从容易做到的一步开始。",
            insight = AiInsight(
                task = AiInsightTask.NEXT_STEP,
                primary = AiInsightSuggestion(
                    title = "先按自己的节奏开始",
                    bodyMarkdown = "可以先准备一顿方便的正餐。",
                    evidenceIds = emptyList(),
                ),
                nextStepFocus = NextStepFocus.TRACKING,
            ),
        )
        assertTrue(
            AiInsightValidator.validate(
                general,
                AiInsightTask.NEXT_STEP,
                noDataContext,
                AiInsightCapabilities(emptySet()),
            ) is AiInsightValidationResult.Valid,
        )
        assertRejected(
            validate(
                general.copy(
                    insight = general.insight!!.copy(
                        primary = general.insight.primary.copy(evidenceIds = emptyList()),
                        nextStepFocus = NextStepFocus.KEEP_RHYTHM,
                    ),
                ),
            ),
            AiInsightRejectCode.INVALID_EVIDENCE_COUNT,
        )
    }

    private fun validate(envelope: AiEnvelope) = AiInsightValidator.validate(
        envelope,
        AiInsightTask.NEXT_STEP,
        context,
        AiInsightCapabilities(emptySet()),
    )

    private fun envelope(
        task: AiInsightTask,
        focus: NextStepFocus?,
        evidenceIds: List<String>,
    ): AiEnvelope = AiEnvelope(
        kind = AiResponseKind.INSIGHT,
        text = "先按当前记录观察。",
        insight = AiInsight(
            task = task,
            primary = AiInsightSuggestion(
                title = "先保持当前节奏",
                bodyMarkdown = "现在更适合继续记录。\n\n- 不急着调整目标",
                evidenceIds = evidenceIds,
            ),
            alternatives = emptyList(),
            nextStepFocus = focus,
        ),
    )

    private fun assertRejected(result: AiInsightValidationResult, code: AiInsightRejectCode) {
        assertEquals(AiInsightValidationResult.Rejected(code), result)
    }
}
