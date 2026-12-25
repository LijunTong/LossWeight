package com.joont.loseweight.domain.ai

import com.joont.loseweight.domain.photo.PhotoKind
import com.joont.loseweight.domain.photo.PhotoNutritionEvaluator
import com.joont.loseweight.domain.photo.PhotoParseResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

    @Test
    fun `照片识别卡以照片信封保存并能完整恢复`() {
        val reading = """{"type":"PHOTO_NUTRITION","photo":{"kind":"NUTRITION_LABEL","names":[{"text":"原味酸奶","language":"zh"}],"basis":"PER_100_G","serving":{"description":"每100克","gramsLow":100,"gramsHigh":100,"origin":"LABEL"},"shownPortion":{"description":"一份","gramsLow":150,"gramsHigh":150,"origin":"LABEL"},"kcal":{"kind":"label","value":80.0,"unit":"kcal","printedText":"能量 335千焦","printedValue":335,"printedUnit":"千焦"},"proteinG":{"kind":"label","value":3.2,"unit":"g","printedText":"蛋白质 3.2克","printedValue":3.2,"printedUnit":"克"},"fatG":{"kind":"label","value":3.6,"unit":"g","printedText":"脂肪 3.6克","printedValue":3.6,"printedUnit":"克"},"carbsG":{"kind":"label","value":9.0,"unit":"g","printedText":"碳水化合物 9.0克","printedValue":9.0,"printedUnit":"克"},"sodiumMg":{"kind":"unknown","unit":"mg"},"confidence":"HIGH","issues":[],"assumptions":[]}}"""
        val payload = (PhotoNutritionEvaluator.parseModelResponse(reading, PhotoKind.NUTRITION_LABEL) as PhotoParseResult.Success).payload
        val saved = AiStoredEnvelopeCodec.encodePhoto(AiEnvelope(kind = AiResponseKind.PHOTO_NUTRITION, text = "这是从标签读到的结果。", photo = payload))
        val decodedResult = AiStoredEnvelopeCodec.decode(saved)
        assertTrue(decodedResult.toString(), decodedResult is AiStoredDecodeResult.Success)
        val decoded = decodedResult as AiStoredDecodeResult.Success

        assertEquals(4, decoded.stored.schemaVersion)
        assertEquals(AiResponseKind.PHOTO_NUTRITION, decoded.stored.envelope.kind)
        assertEquals(payload, decoded.stored.envelope.photo)
        assertEquals("这是从标签读到的结果。", decoded.stored.envelope.text)
    }
}
