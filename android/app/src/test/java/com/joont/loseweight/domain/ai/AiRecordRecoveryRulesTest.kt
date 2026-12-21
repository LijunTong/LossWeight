package com.joont.loseweight.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiRecordRecoveryRulesTest {
    @Test
    fun `明确跑步记录且 AI 声称已记下但缺草稿时生成待确认运动草稿`() {
        val envelope = AiRecordRecoveryRules.recover(
            userText = "嗯，我今天在外面跑了30分钟步。",
            assistantText = "帮你记下今天的户外跑步，运动消耗不抵扣饮食额度。",
        )

        val draft = envelope!!.drafts.single() as ExerciseDraft
        assertEquals(AiResponseKind.RECORD_DRAFTS, envelope.kind)
        assertEquals("跑步", draft.name)
        assertEquals(30, draft.durationMin)
        assertNull(draft.date)
        assertTrue(envelope.text.contains("确认"))
        val encoded = AiEnvelopeEncoder.encodeRecordDrafts(envelope)
        val decoded = (AiStoredEnvelopeCodec.decode(encoded) as AiStoredDecodeResult.Success).stored.envelope
        assertEquals(AiResponseKind.RECORD_DRAFTS, decoded.kind)
        assertEquals("跑步", (decoded.drafts.single() as ExerciseDraft).name)
    }

    @Test
    fun `常见运动类型和时长能从明确记录描述恢复`() {
        listOf(
            "我今天快走了40分钟" to "快走",
            "帮我记一下今天骑车30分钟" to "骑行",
            "今天游泳了45分钟" to "游泳",
            "今天跳绳20分钟" to "跳绳",
        ).forEach { (userText, expectedName) ->
            val envelope = AiRecordRecoveryRules.recover(
                userText = userText,
                assistantText = "好的，已帮你记录今天的运动。",
            )
            assertEquals(expectedName, (envelope!!.drafts.single() as ExerciseDraft).name)
        }
    }

    @Test
    fun `提问否定明确拒绝或无时长时不生成运动草稿`() {
        assertNull(
            AiRecordRecoveryRules.recover(
                "跑步30分钟能消耗多少热量？",
                "一般可以消耗二百多千卡。",
            ),
        )
        assertNull(
            AiRecordRecoveryRules.recover(
                "我今天跑了30分钟，但先不要记录。",
                "好的，已帮你记下今天的跑步。",
            ),
        )
        assertNull(
            AiRecordRecoveryRules.recover(
                "我今天出去跑了步。",
                "已帮你记下今天的跑步。",
            ),
        )
        assertNull(
            AiRecordRecoveryRules.recover(
                "我今天在外面跑了30分钟步。",
                "还没有记下今天的跑步，请确认是否保存。",
            ),
        )
    }

    @Test
    fun `模型已返回运动草稿时不重复补草稿`() {
        val existing = AiEnvelope(
            kind = AiResponseKind.RECORD_DRAFTS,
            text = "已识别到运动记录，请确认后记录。",
            drafts = listOf(
                ExerciseDraft(
                    date = null,
                    typeId = "run",
                    name = "跑步",
                    durationMin = 30,
                ),
            ),
        )
        val encoded = AiEnvelopeEncoder.encodeRecordDrafts(existing)

        assertNull(
            AiRecordRecoveryRules.recover(
                userText = "我今天在外面跑了30分钟步。",
                assistantText = "已帮你记下今天的户外跑步。",
                existingStructuredJson = encoded,
            ),
        )
    }
}
