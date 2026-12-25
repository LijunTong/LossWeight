package com.joont.loseweight.domain.ai

import com.joont.loseweight.domain.model.MealType
import com.joont.loseweight.domain.photo.MeasureOrigin
import com.joont.loseweight.domain.photo.NumericRange
import com.joont.loseweight.domain.photo.PhotoKind
import com.joont.loseweight.domain.photo.PhotoNutritionPayload
import com.joont.loseweight.domain.photo.PhotoStatus
import com.joont.loseweight.domain.rules.StoredRecordLimits
import java.time.LocalDate
import kotlin.math.roundToInt

/** 把照片识别结果变成可编辑草稿；区间只取中值用于草稿，来源和范围仍明确保留。 */
object AiPhotoMealDraftFactory {
    private data class DraftValues(
        val name: String,
        val grams: Double,
        val kcal: NumericRange,
        val protein: NumericRange,
        val fat: NumericRange,
        val carbs: NumericRange,
        val origin: MeasureOrigin,
    )

    fun canPrepare(payload: PhotoNutritionPayload): Boolean = values(payload) != null

    fun draftFrom(
        payload: PhotoNutritionPayload,
        today: LocalDate,
        meal: MealType,
    ): FoodDraft? {
        val values = values(payload) ?: return null
        val note = "按识别区间中值准备草稿，不是精确读数；请在确认前核对份量。"
        val rangeNote = "原始区间：热量 ${format(values.kcal.low)}–${format(values.kcal.high)} kcal，" +
            "蛋白质 ${format(values.protein.low)}–${format(values.protein.high)} g，" +
            "脂肪 ${format(values.fat.low)}–${format(values.fat.high)} g，" +
            "碳水 ${format(values.carbs.low)}–${format(values.carbs.high)} g。"
        return FoodDraft(
            date = today.toString(),
            meal = meal.name,
            name = values.name,
            grams = values.grams,
            kcal = values.kcal.midpoint(),
            proteinG = values.protein.midpoint(),
            fatG = values.fat.midpoint(),
            carbsG = values.carbs.midpoint(),
            matchedFoodId = null,
            assumptions = listOf(note, rangeNote),
            photoOrigin = values.origin,
        )
    }

    private fun values(payload: PhotoNutritionPayload): DraftValues? {
        if (payload.status != PhotoStatus.ANALYZED && payload.status != PhotoStatus.NEEDS_REVIEW) return null
        val total = payload.total ?: return null
        val kcal = usable(total.kcal, 0.0..5000.0) ?: return null
        val protein = usable(total.proteinG, 0.0..1000.0) ?: return null
        val fat = usable(total.fatG, 0.0..1000.0) ?: return null
        val carbs = usable(total.carbsG, 0.0..1000.0) ?: return null
        val gramsRange = payload.totalGrams?.takeIf {
            it.low.isFinite() && it.high.isFinite() && it.low <= it.high
        }
        val grams = payload.userGrams ?: gramsRange?.midpoint() ?: return null
        if (!grams.isFinite() || grams !in 1.0..2000.0) return null
        val origin = if (payload.kind == PhotoKind.NUTRITION_LABEL &&
            listOf(kcal, protein, fat, carbs).all { it.origin == MeasureOrigin.LABEL }
        ) {
            MeasureOrigin.LABEL
        } else {
            MeasureOrigin.ESTIMATE
        }
        val name = (payload.names + payload.candidateNames)
            .mapNotNull { it.text.trim().takeIf(String::isNotEmpty) }
            .firstOrNull()
            ?.take(StoredRecordLimits.MAX_FOOD_NAME)
            ?.trim()
            ?.takeIf(String::isNotEmpty)
            ?: "未确认名称"
        return DraftValues(name, grams, kcal, protein, fat, carbs, origin)
    }

    private fun usable(range: NumericRange?, bounds: ClosedFloatingPointRange<Double>): NumericRange? {
        if (range == null) return null
        if (!range.low.isFinite() || !range.high.isFinite() || range.low > range.high) return null
        if (range.low !in bounds || range.high !in bounds) return null
        return range
    }

    private fun NumericRange.midpoint(): Double = (low + high) / 2.0

    private fun format(value: Double): String =
        if (value == value.roundToInt().toDouble()) value.roundToInt().toString()
        else ((value * 10).roundToInt() / 10.0).toString()
}
