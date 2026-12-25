package com.joont.loseweight.domain.photo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoNutritionEvaluatorTest {
    private fun label(
        kcal: AmountReading = AmountReading.Label(value = 160.0, unit = "kcal", printedText = "能量 670千焦", printedValue = 670.0, printedUnit = "千焦"),
        protein: AmountReading = label(8.0, "g"),
        fat: AmountReading = label(4.2, "g"),
        carbs: AmountReading = label(22.0, "g"),
        sodium: AmountReading = label(320.0, "mg"),
        basis: NutrientBasis = NutrientBasis.PER_100_G,
        serving: ServingReading? = ServingReading("每100克", 100.0, 100.0, MeasureOrigin.LABEL),
        shown: ServingReading = ServingReading("每份30克", 30.0, 30.0, MeasureOrigin.LABEL),
        issues: List<String> = emptyList(),
    ) = AnalysisReading(
        kind = PhotoKind.NUTRITION_LABEL,
        names = listOf(NameReading("示例蛋白棒", "zh")),
        basis = basis,
        serving = serving,
        shownPortion = shown,
        kcal = kcal,
        proteinG = protein,
        fatG = fat,
        carbsG = carbs,
        sodiumMg = sodium,
        confidence = ReadingConfidence.HIGH,
        issues = issues,
    )

    private fun label(value: Double, unit: String) =
        AmountReading.Label(value = value, unit = unit, printedText = "$value$unit", printedValue = value, printedUnit = unit)

    @Test
    fun `label reads kcal from printed kilojoules and scales serving without changing printed source`() {
        val payload = PhotoNutritionEvaluator.evaluate(label(), userGrams = 60.0)

        assertEquals(PhotoStatus.ANALYZED, payload.status)
        val kcal = payload.total?.kcal!!
        assertEquals(670.0 / 4.184 * 0.6, kcal.low, 1e-9)
        assertEquals(MeasureOrigin.LABEL, kcal.origin)
        assertTrue(payload.derivedFromUserGrams)
        assertEquals(670.0, (payload.reading?.kcal as AmountReading.Label).printedValue)
        assertEquals("千焦", (payload.reading?.kcal as AmountReading.Label).printedUnit)
        assertEquals(MeasureOrigin.USER_INPUT, payload.totalGrams?.origin)
    }

    @Test
    fun `label without serving quantity defaults to one hundred grams and says so`() {
        val payload = PhotoNutritionEvaluator.evaluate(
            label(
                kcal = label(160.0, "kcal"),
                shown = ServingReading("每100克", 100.0, 100.0, MeasureOrigin.LABEL),
            ),
        )
        assertEquals(160.0, payload.total?.kcal?.low!!, 1e-9)
        assertEquals(100.0, payload.totalGrams?.low!!, 1e-9)
        assertEquals(MeasureOrigin.LABEL, payload.total?.proteinG?.origin)
    }

    @Test
    fun `per serving label with grams converts to per hundred grams`() {
        val payload = PhotoNutritionEvaluator.evaluate(
            label(
                kcal = label(135.0, "kcal"),
                protein = label(7.5, "g"),
                fat = label(2.0, "g"),
                carbs = label(21.0, "g"),
                sodium = label(150.0, "mg"),
                basis = NutrientBasis.PER_SERVING,
                serving = ServingReading("每份45克", 45.0, 45.0, MeasureOrigin.LABEL),
                shown = ServingReading("每份45克", 45.0, 45.0, MeasureOrigin.LABEL),
            ),
        )
        assertEquals(300.0, payload.per100g!!.kcal!!.low, 1e-9)
        assertEquals(135.0, payload.total!!.kcal!!.high, 1e-9)
        assertEquals(7.5 / 45.0 * 100.0, payload.per100g!!.proteinG!!.low, 1e-9)
        assertEquals(PhotoStatus.ANALYZED, payload.status)
    }

    @Test
    fun `per 100ml label scales shown volume and keeps per100ml`() {
        val payload = PhotoNutritionEvaluator.evaluate(
            label(
                kcal = label(45.0, "kcal"),
                protein = label(0.0, "g"),
                fat = label(0.0, "g"),
                carbs = label(11.0, "g"),
                sodium = label(20.0, "mg"),
                basis = NutrientBasis.PER_100_ML,
                serving = ServingReading("每100毫升", volumeMlLow = 100.0, volumeMlHigh = 100.0, origin = MeasureOrigin.LABEL),
                shown = ServingReading("每瓶330毫升", volumeMlLow = 330.0, volumeMlHigh = 330.0, origin = MeasureOrigin.LABEL),
            ),
        )

        assertEquals(PhotoStatus.ANALYZED, payload.status)
        assertEquals(45.0, payload.per100ml!!.kcal!!.low, 1e-9)
        assertEquals(148.5, payload.total!!.kcal!!.low, 1e-9)
        assertEquals(330.0, payload.totalVolumeMl!!.low, 1e-9)
        assertEquals(330.0, payload.shownPortion!!.high, 1e-9)
        assertEquals("ml", payload.totalVolumeMl!!.unit)
        assertTrue(payload.derivedFromUserVolumeMl.not())
    }

    @Test
    fun `per 100g basis with only milliliter description is treated as volume`() {
        val payload = PhotoNutritionEvaluator.evaluate(
            label(
                kcal = label(35.6, "kcal"),
                protein = label(0.0, "g"),
                fat = label(0.0, "g"),
                carbs = label(8.6, "g"),
                sodium = label(19.0, "mg"),
                basis = NutrientBasis.PER_100_G,
                serving = ServingReading("每100毫升", origin = MeasureOrigin.LABEL),
                shown = ServingReading("每100毫升", origin = MeasureOrigin.LABEL),
            ),
        )

        assertEquals(35.6, payload.per100ml!!.kcal!!.low, 1e-9)
        assertNull(payload.per100g)
        assertEquals(100.0, payload.totalVolumeMl!!.low, 1e-9)
        assertNull(payload.totalGrams)
        assertTrue(PhotoIssueCode.UNKNOWN_SERVING_GRAMS !in payload.issues)
    }

    @Test
    fun `per 100ml label with user volume scales total and marks user input`() {
        val payload = PhotoNutritionEvaluator.evaluate(
            label(
                kcal = label(45.0, "kcal"),
                protein = label(0.0, "g"),
                fat = label(0.0, "g"),
                carbs = label(11.0, "g"),
                sodium = label(20.0, "mg"),
                basis = NutrientBasis.PER_100_ML,
                serving = ServingReading("每100毫升", volumeMlLow = 100.0, volumeMlHigh = 100.0, origin = MeasureOrigin.LABEL),
                shown = ServingReading("每瓶330毫升", volumeMlLow = 330.0, volumeMlHigh = 330.0, origin = MeasureOrigin.LABEL),
            ),
            userVolumeMl = 500.0,
        )

        assertEquals(PhotoStatus.ANALYZED, payload.status)
        assertEquals(225.0, payload.total!!.kcal!!.low, 1e-9)
        assertEquals(500.0, payload.totalVolumeMl!!.low, 1e-9)
        assertEquals(MeasureOrigin.USER_INPUT, payload.totalVolumeMl!!.origin)
        assertEquals(500.0, payload.userVolumeMl!!, 0.0)
        assertTrue(payload.derivedFromUserVolumeMl)
    }

    @Test
    fun `per serving label with milliliters converts to per hundred milliliters`() {
        val payload = PhotoNutritionEvaluator.evaluate(
            label(
                kcal = label(100.0, "kcal"),
                protein = label(2.0, "g"),
                fat = label(2.0, "g"),
                carbs = label(18.0, "g"),
                sodium = label(60.0, "mg"),
                basis = NutrientBasis.PER_SERVING,
                serving = ServingReading("每份250毫升", volumeMlLow = 250.0, volumeMlHigh = 250.0, origin = MeasureOrigin.LABEL),
                shown = ServingReading("每份250毫升", volumeMlLow = 250.0, volumeMlHigh = 250.0, origin = MeasureOrigin.LABEL),
            ),
        )

        assertEquals(PhotoStatus.ANALYZED, payload.status)
        assertEquals(40.0, payload.per100ml!!.kcal!!.low, 1e-9)
        assertEquals(100.0, payload.total!!.kcal!!.low, 1e-9)
        assertEquals(250.0, payload.totalVolumeMl!!.low, 1e-9)
        assertNull(payload.per100g)
    }

    @Test
    fun `per 100ml label with unknown shown volume asks for clarification`() {
        val payload = PhotoNutritionEvaluator.evaluate(
            label(
                kcal = label(45.0, "kcal"),
                protein = label(0.0, "g"),
                fat = label(0.0, "g"),
                carbs = label(11.0, "g"),
                sodium = label(20.0, "mg"),
                basis = NutrientBasis.PER_100_ML,
                serving = null,
                shown = ServingReading("每瓶", origin = MeasureOrigin.LABEL),
            ),
        )

        assertEquals(PhotoStatus.NEEDS_CLARIFICATION, payload.status)
        assertTrue(PhotoIssueCode.UNKNOWN_SERVING_VOLUME in payload.issues)
        assertEquals(100.0, payload.totalVolumeMl!!.low, 1e-9)
        assertEquals(45.0, payload.total!!.kcal!!.low, 1e-9)
    }

    @Test
    fun `label kcal metadata cannot silently treat kilojoule as kcal`() {
        val broken = AmountReading.Label(value = 670.0, unit = "kcal", printedText = "能量 670千焦", printedValue = 670.0, printedUnit = "千焦")
        val payload = PhotoNutritionEvaluator.evaluate(label(kcal = broken))
        assertEquals(670.0 / 4.184, payload.per100g!!.kcal!!.low, 1e-9)
    }

    @Test
    fun `label not readable is retake and never carries a recordable total`() {
        val payload = PhotoNutritionEvaluator.evaluate(
            label(kcal = AmountReading.Unknown("kcal"), issues = listOf("LABEL_UNREADABLE", "MISSING_ENERGY")),
        )
        assertEquals(PhotoStatus.NEEDS_RETAKE, payload.status)
        assertNull(payload.total)
        assertEquals(ReadingConfidence.LOW, payload.confidence)
        assertTrue(PhotoIssueCode.LABEL_UNREADABLE in payload.issues)
    }

    @Test
    fun `label energy mismatch and implausible macro force review and low confidence`() {
        val payload = PhotoNutritionEvaluator.evaluate(
            label(
                kcal = label(700.0, "kcal"),
                protein = label(1.0, "g"),
                fat = label(1.0, "g"),
                carbs = label(1.0, "g"),
            ),
        )
        assertEquals(PhotoStatus.NEEDS_REVIEW, payload.status)
        assertTrue(PhotoIssueCode.INCONSISTENT_MACROS in payload.issues)
        assertEquals(ReadingConfidence.LOW, payload.confidence)
    }

    @Test
    fun `missing protein on label needs clarification rather than a zero`() {
        val payload = PhotoNutritionEvaluator.evaluate(label(protein = AmountReading.Unknown("g")))
        assertEquals(PhotoStatus.NEEDS_CLARIFICATION, payload.status)
        assertNull(payload.total?.proteinG)
        assertTrue(PhotoIssueCode.MISSING_MACRO in payload.issues)
    }

    @Test
    fun `label estimate value is rejected because labels must be read`() {
        val payload = PhotoNutritionEvaluator.evaluate(
            label(kcal = AmountReading.Estimate(low = 140.0, high = 170.0, unit = "kcal")),
        )
        assertTrue(PhotoIssueCode.UNIT_AMBIGUOUS in payload.issues)
        assertEquals(PhotoStatus.NEEDS_RETAKE, payload.status)
        assertNull(payload.total)
    }

    private fun dish(
        kcal: AmountReading? = AmountReading.Estimate(low = 420.0, high = 620.0, unit = "kcal"),
        protein: AmountReading? = AmountReading.Estimate(low = 16.0, high = 24.0, unit = "g"),
        fat: AmountReading? = AmountReading.Estimate(low = 12.0, high = 22.0, unit = "g"),
        carbs: AmountReading? = AmountReading.Estimate(low = 45.0, high = 70.0, unit = "g"),
        sodium: AmountReading? = AmountReading.Unknown("mg"),
        shown: ServingReading? = ServingReading("图中一份", 180.0, 260.0, MeasureOrigin.ESTIMATE),
        issues: List<String> = emptyList(),
        confidence: ReadingConfidence = ReadingConfidence.MEDIUM,
    ) = AnalysisReading(
        kind = PhotoKind.DISH_PHOTO,
        names = listOf(NameReading("番茄炒蛋盖饭", "zh")),
        basis = NutrientBasis.PER_SERVING,
        shownPortion = shown,
        kcal = kcal,
        proteinG = protein,
        fatG = fat,
        carbsG = carbs,
        sodiumMg = sodium,
        confidence = confidence,
        issues = issues,
        assumptions = listOf("按一份约220克估算，含烹调用油"),
    )

    @Test
    fun `dish estimates remain ranges and are normalized to shown portion`() {
        val payload = PhotoNutritionEvaluator.evaluate(dish())
        assertEquals(PhotoKind.DISH_PHOTO, payload.kind)
        assertEquals(PhotoStatus.ANALYZED, payload.status)
        assertEquals(420.0, payload.total!!.kcal!!.low, 1e-9)
        assertEquals(620.0, payload.total!!.kcal!!.high, 1e-9)
        assertEquals(MeasureOrigin.ESTIMATE, payload.total!!.kcal!!.origin)
        assertEquals(MediumExpectedKcal, payload.per100g!!.kcal!!.low, 1e-9)
        assertTrue(payload.per100g!!.kcal!!.low < payload.per100g!!.kcal!!.high)
        assertTrue(payload.derivedFromUserGrams.not())
    }

    private val MediumExpectedKcal = 420.0 / 220.0 * 100.0

    @Test
    fun `dish single point estimate is not accepted as an estimate interval`() {
        val payload = PhotoNutritionEvaluator.evaluate(
            dish(kcal = AmountReading.Estimate(low = 500.0, high = 500.0, unit = "kcal")),
        )
        assertTrue(PhotoIssueCode.IMPLAUSIBLE_VALUE in payload.issues)
        assertTrue(PhotoStatus.NEEDS_REVIEW == payload.status || PhotoStatus.NEEDS_CLARIFICATION == payload.status)
        assertNotRecordable(payload)
    }

    @Test
    fun `dish with only one serving gram bound asks for clarification and has no recordable total`() {
        val payload = PhotoNutritionEvaluator.evaluate(dish(shown = ServingReading("一盘", 220.0, null, MeasureOrigin.ESTIMATE)))
        assertEquals(PhotoStatus.NEEDS_CLARIFICATION, payload.status)
        assertNull(payload.total)
        assertTrue(PhotoIssueCode.UNKNOWN_SERVING_GRAMS in payload.issues)
    }

    @Test
    fun `dish user grams outside estimated portion are flagged low confidence`() {
        val payload = PhotoNutritionEvaluator.evaluate(dish(), userGrams = 500.0)
        assertEquals(PhotoStatus.ANALYZED, payload.status)
        assertTrue(payload.userGramsOutsideEstimate)
        assertEquals(ReadingConfidence.LOW, payload.confidence)
        assertTrue(PhotoIssueCode.USER_GRAMS_OUTSIDE_ESTIMATE in payload.issues)
        assertEquals(500.0, payload.totalGrams!!.low, 1e-9)
        assertEquals(420.0 / 220.0 * 500.0, payload.total!!.kcal!!.low, 1e-9)
        assertTrue(payload.derivedFromUserGrams)
    }

    @Test
    fun `dish not food is retake instead of estimating zero calories`() {
        val payload = PhotoNutritionEvaluator.evaluate(dish(issues = listOf("NOT_FOOD"), confidence = ReadingConfidence.LOW))
        assertEquals(PhotoStatus.NEEDS_RETAKE, payload.status)
        assertNull(payload.total)
    }

    @Test
    fun `multiple dishes request clarification and keep candidate names`() {
        val reading = dish(issues = listOf("MULTIPLE_DISHES"), confidence = ReadingConfidence.LOW).copy(
            names = listOf(NameReading("番茄炒蛋"), NameReading("清炒西兰花")),
        )
        val payload = PhotoNutritionEvaluator.evaluate(reading)
        assertEquals(PhotoStatus.NEEDS_CLARIFICATION, payload.status)
        assertEquals(listOf("番茄炒蛋", "清炒西兰花"), payload.candidateNames.map { it.text })
        assertNotNull(payload.total)
    }

    @Test
    fun `model response parser accepts fenced action and rejects wrong photo kind`() {
        val raw = """
            说明
            ```json
            {"type":"PHOTO_NUTRITION","photo":{"kind":"DISH_PHOTO","names":[{"text":"米饭","language":"zh"}],"basis":"PER_SERVING","shownPortion":{"description":"一碗","gramsLow":150,"gramsHigh":200,"origin":"ESTIMATE"},"kcal":{"kind":"estimate","low":180,"high":240,"unit":"kcal"},"proteinG":{"kind":"estimate","low":3,"high":5,"unit":"g"},"fatG":{"kind":"estimate","low":0.3,"high":0.8,"unit":"g"},"carbsG":{"kind":"estimate","low":39,"high":53,"unit":"g"},"confidence":"MEDIUM","issues":[],"assumptions":["按一碗米饭估算"]}}
            ```
        """.trimIndent()
        val parsed = PhotoNutritionEvaluator.parseModelResponse(raw, PhotoKind.DISH_PHOTO)
        assertTrue(parsed is PhotoParseResult.Success)
        val payload = (parsed as PhotoParseResult.Success).payload
        assertEquals(180.0, payload.total!!.kcal!!.low, 1e-9)
        assertEquals(PhotoFailure.WRONG_KIND, (PhotoNutritionEvaluator.parseModelResponse(raw, PhotoKind.NUTRITION_LABEL) as PhotoParseResult.Failure).reason)
    }

    @Test
    fun `model response parser fails on prose without json`() {
        assertEquals(PhotoFailure.NOT_JSON, (PhotoNutritionEvaluator.parseModelResponse("这看起来像苹果", PhotoKind.DISH_PHOTO) as PhotoParseResult.Failure).reason)
    }

    private fun assertNotRecordable(payload: PhotoNutritionPayload) {
        assertTrue(payload.status != PhotoStatus.ANALYZED)
    }
}
