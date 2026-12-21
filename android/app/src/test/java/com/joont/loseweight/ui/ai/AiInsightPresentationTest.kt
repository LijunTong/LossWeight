package com.joont.loseweight.ui.ai

import com.joont.loseweight.domain.ai.AiEvidenceFact
import com.joont.loseweight.domain.ai.AiEvidenceKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AiInsightPresentationTest {
    @Test
    fun `从保存事实还原营养评估且不读取当前数据`() {
        val evidence = listOf(
            fact("nutrition.effective_diet_days_14", number = 8.0),
            fact("nutrition.data_sufficient", flag = true),
            fact("nutrition.avg_kcal_effective", number = 1450.0),
            fact("nutrition.kcal_delta_target", number = -50.0),
            fact("nutrition.avg_protein_effective", number = 68.0),
            fact("nutrition.protein_delta_target", number = -15.0),
            fact("nutrition.avg_fat_effective", number = 41.0),
            fact("nutrition.fat_delta_target", number = -2.0),
            fact("nutrition.avg_carbs_effective", number = 190.0),
            fact("nutrition.carbs_delta_target", number = -15.0),
            fact("nutrition.protein_target_days", number = 3.0),
            fact("nutrition.required_protein_days", number = 5.0),
        )

        val assessment = AiInsightPresentation.assessmentFromEvidence(evidence)

        assertNotNull(assessment)
        assertEquals(8, assessment!!.effectiveDietDays)
        assertEquals(1450.0, assessment.averageKcal!!, 0.0)
        assertEquals(3, assessment.proteinTargetDays)
        assertEquals(5, assessment.requiredProteinTargetDays)
    }

    @Test
    fun `数据不足事实不补造平均值`() {
        val assessment = AiInsightPresentation.assessmentFromEvidence(
            listOf(
                fact("nutrition.effective_diet_days_14", number = 4.0),
                fact("nutrition.data_sufficient", flag = false),
            ),
        )!!
        assertEquals(4, assessment.effectiveDietDays)
        assertFalse(assessment.dataSufficient)
        assertNull(assessment.averageKcal)
        assertNull(assessment.proteinTargetDays)
    }

    @Test
    fun `事实转成固定标签和值且未知事实不回显`() {
        val presentation = AiInsightPresentation.evidenceView(
            fact("today.remaining.kcal", number = 300.0),
        )!!
        assertEquals(AiEvidenceLabel.TODAY_REMAINING_KCAL, presentation.label)
        assertEquals("300 kcal", presentation.valueText)
        assertEquals(
            AiEvidenceLabel.NEXT_FOCUS,
            AiInsightPresentation.evidenceView(
                fact("next.focus", codes = listOf("TRACKING")),
            )!!.label,
        )
        assertNull(AiInsightPresentation.evidenceView(fact("unknown.fact", number = 99.0)))
    }

    private fun fact(
        id: String,
        number: Double? = null,
        flag: Boolean? = null,
        codes: List<String> = emptyList(),
    ) = AiEvidenceFact(
        id = id,
        kind = AiEvidenceKind.NUTRITION,
        numberValue = number,
        flagValue = flag,
        codes = codes,
        observedEpochDay = 100,
    )
}
