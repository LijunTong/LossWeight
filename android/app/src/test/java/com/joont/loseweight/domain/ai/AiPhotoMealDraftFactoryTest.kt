package com.joont.loseweight.domain.ai

import com.joont.loseweight.domain.model.MealType
import com.joont.loseweight.domain.photo.MeasureOrigin
import com.joont.loseweight.domain.photo.NameReading
import com.joont.loseweight.domain.photo.NutrientRangeSet
import com.joont.loseweight.domain.photo.NumericRange
import com.joont.loseweight.domain.photo.PhotoKind
import com.joont.loseweight.domain.photo.PhotoNutritionPayload
import com.joont.loseweight.domain.photo.PhotoStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AiPhotoMealDraftFactoryTest {
    private val today = LocalDate.of(2026, 12, 25)

    @Test
    fun `标签读数用区间中值准备草稿并保留原始范围`() {
        val payload = payload(
            kind = PhotoKind.NUTRITION_LABEL,
            origin = MeasureOrigin.LABEL,
            kcal = range(300.0, 320.0, "kcal", MeasureOrigin.LABEL),
            protein = range(20.0, 24.0, "g", MeasureOrigin.LABEL),
            fat = range(8.0, 10.0, "g", MeasureOrigin.LABEL),
            carbs = range(30.0, 36.0, "g", MeasureOrigin.LABEL),
            grams = range(200.0, 300.0, "g", MeasureOrigin.LABEL),
        )

        val draft = AiPhotoMealDraftFactory.draftFrom(payload, today, MealType.DINNER)

        assertEquals("全麦吐司", draft.name)
        assertEquals(today.toString(), draft.date)
        assertEquals(MealType.DINNER.name, draft.meal)
        assertEquals(250.0, draft.grams!!, 0.0)
        assertEquals(310.0, draft.kcal!!, 0.0)
        assertEquals(22.0, draft.proteinG!!, 0.0)
        assertEquals(9.0, draft.fatG!!, 0.0)
        assertEquals(33.0, draft.carbsG!!, 0.0)
        assertEquals(MeasureOrigin.LABEL, draft.photoOrigin)
        assertNull(draft.matchedFoodId)
        assertTrue(draft.assumptions.any { "标签读数按当前份量换算" in it })
        assertTrue(draft.assumptions.any { "300–320 kcal" in it })
    }

    @Test
    fun `实物估算和混合来源都只标记为估算草稿`() {
        val dish = payload(
            kind = PhotoKind.DISH_PHOTO,
            origin = MeasureOrigin.ESTIMATE,
            names = emptyList(),
            candidates = listOf(NameReading("番茄炒蛋盖饭")),
            status = PhotoStatus.NEEDS_REVIEW,
            userGrams = 180.0,
        )
        val mixed = payload(
            kind = PhotoKind.NUTRITION_LABEL,
            origin = MeasureOrigin.LABEL,
            carbs = range(30.0, 36.0, "g", MeasureOrigin.ESTIMATE),
        )

        val dishDraft = AiPhotoMealDraftFactory.draftFrom(dish, today, MealType.LUNCH)
        val mixedDraft = AiPhotoMealDraftFactory.draftFrom(mixed, today, MealType.BREAKFAST)

        assertEquals("番茄炒蛋盖饭", dishDraft.name)
        assertEquals(180.0, dishDraft.grams!!, 0.0)
        assertEquals(MeasureOrigin.ESTIMATE, dishDraft.photoOrigin)
        assertEquals(MeasureOrigin.ESTIMATE, mixedDraft.photoOrigin)
    }

    @Test
    fun `缺少完整区间或需要澄清的结果仍生成可补填草稿`() {
        val missingProtein = payload(protein = null)
        val needsClarification = payload(status = PhotoStatus.NEEDS_CLARIFICATION)
        val missingGrams = payload(grams = null)
        val invalidRange = payload(kcal = NumericRange(500.0, 400.0, "kcal", MeasureOrigin.ESTIMATE))
        val invalidUserGrams = payload(userGrams = 0.0)

        val missingProteinDraft = AiPhotoMealDraftFactory.draftFrom(missingProtein, today, MealType.DINNER)
        assertNull(missingProteinDraft.proteinG)
        assertEquals(300.0, missingProteinDraft.kcal!!, 0.0)
        assertEquals(250.0, missingProteinDraft.grams!!, 0.0)
        assertTrue(missingProteinDraft.assumptions.any { "部分营养值未识别" in it })

        val clarificationDraft = AiPhotoMealDraftFactory.draftFrom(needsClarification, today, MealType.DINNER)
        assertEquals(300.0, clarificationDraft.kcal!!, 0.0)
        assertEquals(250.0, clarificationDraft.grams!!, 0.0)

        val missingGramsDraft = AiPhotoMealDraftFactory.draftFrom(missingGrams, today, MealType.DINNER)
        assertNull(missingGramsDraft.grams)
        assertEquals(300.0, missingGramsDraft.kcal!!, 0.0)

        val invalidRangeDraft = AiPhotoMealDraftFactory.draftFrom(invalidRange, today, MealType.DINNER)
        assertNull(invalidRangeDraft.kcal)
        assertEquals(21.0, invalidRangeDraft.proteinG!!, 0.0)

        val invalidUserGramsDraft = AiPhotoMealDraftFactory.draftFrom(invalidUserGrams, today, MealType.DINNER)
        assertNull(invalidUserGramsDraft.grams)
        assertEquals(300.0, invalidUserGramsDraft.kcal!!, 0.0)
    }

    @Test
    fun `标签缺少一项营养时保留空值并标为手动补填`() {
        val draft = AiPhotoMealDraftFactory.draftFrom(
            payload(
                kind = PhotoKind.NUTRITION_LABEL,
                origin = MeasureOrigin.LABEL,
                protein = null,
            ),
            today,
            MealType.BREAKFAST,
        )

        assertNull(draft.proteinG)
        assertEquals(300.0, draft.kcal!!, 0.0)
        assertEquals(MeasureOrigin.USER_INPUT, draft.photoOrigin)
        assertTrue(draft.assumptions.any { "部分营养值未识别" in it })
    }

    @Test
    fun `名称和候选都缺失时使用统一占位名`() {
        val draft = AiPhotoMealDraftFactory.draftFrom(
            payload(names = emptyList(), candidates = emptyList()),
            today,
            MealType.DINNER,
        )

        assertEquals(AiPhotoMealDraftFactory.UNCONFIRMED_NAME, draft.name)
    }

    @Test
    fun `只有毫升份量时按一比一换算克数并说明假设`() {
        val draft = AiPhotoMealDraftFactory.draftFrom(
            payload(
                kind = PhotoKind.NUTRITION_LABEL,
                origin = MeasureOrigin.LABEL,
                grams = null,
                volumeMl = range(300.0, 350.0, "ml", MeasureOrigin.LABEL),
            ),
            today,
            MealType.LUNCH,
        )

        assertEquals(325.0, draft.grams!!, 0.0)
        assertEquals(MeasureOrigin.LABEL, draft.photoOrigin)
        assertTrue(draft.assumptions.any { "1 毫升≈1 克" in it })
    }

    @Test
    fun `照片草稿来源可随草稿编码解码且旧草稿保持无来源`() {
        val photoDraft = FoodDraft(
            date = today.toString(),
            meal = MealType.DINNER.name,
            name = "全麦吐司",
            grams = 250.0,
            kcal = 310.0,
            proteinG = 22.0,
            fatG = 9.0,
            carbsG = 33.0,
            matchedFoodId = null,
            assumptions = listOf("草稿"),
            photoOrigin = MeasureOrigin.LABEL,
        )
        val encoded = AiEnvelopeEncoder.encodeRecordDrafts(
            AiEnvelope(AiResponseKind.RECORD_DRAFTS, "这是建议草稿，不代表已经吃过；确认后才会写入", drafts = listOf(photoDraft)),
        )

        val decoded = AiStoredEnvelopeCodec.decode(encoded) as AiStoredDecodeResult.Success
        val restored = decoded.stored.envelope.drafts.single() as FoodDraft

        assertEquals(photoDraft, restored)
        assertEquals(MeasureOrigin.LABEL, restored.photoOrigin)

        val legacy = """{"kind":"RECORD_DRAFTS","text":"请确认","drafts":[{"type":"FOOD","date":"2026-12-25","meal":"DINNER","name":"吐司","grams":100,"kcal":200,"proteinG":6,"fatG":2,"carbsG":30,"assumptions":[]}]}"""
        val legacyRestored = (AiEnvelopeParser.parse(legacy) as AiParseResult.Success).envelope.drafts.single() as FoodDraft
        assertNull(legacyRestored.photoOrigin)
    }

    private fun payload(
        kind: PhotoKind = PhotoKind.DISH_PHOTO,
        status: PhotoStatus = PhotoStatus.ANALYZED,
        origin: MeasureOrigin = MeasureOrigin.ESTIMATE,
        names: List<NameReading> = listOf(NameReading("全麦吐司")),
        candidates: List<NameReading> = emptyList(),
        kcal: NumericRange? = range(280.0, 320.0, "kcal", origin),
        protein: NumericRange? = range(18.0, 24.0, "g", origin),
        fat: NumericRange? = range(8.0, 10.0, "g", origin),
        carbs: NumericRange? = range(30.0, 36.0, "g", origin),
        grams: NumericRange? = range(200.0, 300.0, "g", origin),
        volumeMl: NumericRange? = null,
        userGrams: Double? = null,
        userVolumeMl: Double? = null,
    ) = PhotoNutritionPayload(
        status = status,
        kind = kind,
        names = names,
        total = NutrientRangeSet(kcal = kcal, proteinG = protein, fatG = fat, carbsG = carbs),
        totalGrams = grams,
        totalVolumeMl = volumeMl,
        userGrams = userGrams,
        userVolumeMl = userVolumeMl,
        candidateNames = candidates,
        assumptions = listOf("按一份估算"),
    )

    private fun range(low: Double, high: Double, unit: String, origin: MeasureOrigin) =
        NumericRange(low = low, high = high, unit = unit, origin = origin)
}
