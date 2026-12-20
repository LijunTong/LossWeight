package com.joont.loseweight.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Test

class AiEnvelopeEncoderTest {
    @Test
    fun `编辑后的混合草稿编码后仍可由解析器完整恢复`() {
        val envelope = AiEnvelope(
            kind = AiResponseKind.RECORD_DRAFTS,
            text = "要记录 4 项",
            drafts = listOf(
                WeightDraft(null, 71.0),
                FoodDraft(null, "LUNCH", "炸酱面", 280.0, 680.0, 22.0, 28.0, 90.0, assumptions = listOf("按一碗估算")),
                WaterDraft(null, 250),
                ExerciseDraft(null, "walk", "快走", 30, "MODERATE", 120, null),
            ),
        )
        val parsed = AiEnvelopeParser.parse(AiEnvelopeEncoder.encodeRecordDrafts(envelope)) as AiParseResult.Success
        assertEquals(envelope.drafts, parsed.envelope.drafts)
    }
}
