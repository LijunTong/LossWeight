package com.joont.loseweight.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiStoredEnvelopeTest {
    private val evidence = AiEvidenceFact(
        id = "weight.weigh_ins_14d",
        kind = AiEvidenceKind.WEIGHT,
        numberValue = 2.0,
        observedEpochDay = 100,
    )
    private val envelope = AiEnvelope(
        kind = AiResponseKind.INSIGHT,
        text = "先看记录是否足够。",
        insight = AiInsight(
            task = AiInsightTask.WEIGHT_TREND,
            primary = AiInsightSuggestion(
                title = "目前更适合继续观察",
                bodyMarkdown = "现有称重次数还不足以确认平台期。\n\n- 按原节奏记录",
                evidenceIds = listOf("weight.weigh_ins_14d"),
            ),
        ),
    )

    @Test
    fun `洞察保存与恢复使用引用事实快照`() {
        val encoded = AiStoredEnvelopeCodec.encode(envelope, listOf(evidence))
        val decoded = AiStoredEnvelopeCodec.decode(encoded) as AiStoredDecodeResult.Success

        assertEquals(2, decoded.stored.schemaVersion)
        assertEquals(envelope, decoded.stored.envelope)
        assertEquals(listOf(evidence), decoded.stored.evidence)
    }

    @Test
    fun `旧聊天记录继续按 v1 解码`() {
        val oldAnswer = """{"kind":"ANSWER","text":"旧回答"}"""
        val answer = AiStoredEnvelopeCodec.decode(oldAnswer) as AiStoredDecodeResult.Success
        assertEquals(1, answer.stored.schemaVersion)
        assertEquals(AiResponseKind.ANSWER, answer.stored.envelope.kind)
        assertTrue(answer.stored.evidence.isEmpty())

        val draftEnvelope = AiEnvelope(
            AiResponseKind.RECORD_DRAFTS,
            "请确认",
            drafts = listOf(FoodDraft(null, "LUNCH", "面", 100.0, 200.0, 6.0, 2.0, 30.0)),
        )
        val oldDraft = AiEnvelopeEncoder.encodeRecordDrafts(draftEnvelope)
        val draft = AiStoredEnvelopeCodec.decode(oldDraft) as AiStoredDecodeResult.Success
        assertEquals(1, draft.stored.schemaVersion)
        assertEquals(AiResponseKind.RECORD_DRAFTS, draft.stored.envelope.kind)
    }
}
