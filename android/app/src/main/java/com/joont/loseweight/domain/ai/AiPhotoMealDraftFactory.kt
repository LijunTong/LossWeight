package com.joont.loseweight.domain.ai

import com.joont.loseweight.domain.model.MealType
import com.joont.loseweight.domain.photo.MeasureOrigin
import com.joont.loseweight.domain.photo.NumericRange
import com.joont.loseweight.domain.photo.PhotoKind
import com.joont.loseweight.domain.photo.PhotoNutritionPayload
import com.joont.loseweight.domain.rules.StoredRecordLimits
import java.time.LocalDate
import kotlin.math.roundToInt

/** 把照片识别结果变成可编辑草稿；不完整的结果也保留，缺失项由用户补填。 */
object AiPhotoMealDraftFactory {
    const val UNCONFIRMED_NAME = "未确认名称"

    fun draftFrom(
        payload: PhotoNutritionPayload,
        today: LocalDate,
        meal: MealType,
    ): FoodDraft {
        val total = payload.total
        val kcal = usable(total?.kcal, 0.0..5000.0)
        val protein = usable(total?.proteinG, 0.0..1000.0)
        val fat = usable(total?.fatG, 0.0..1000.0)
        val carbs = usable(total?.carbsG, 0.0..1000.0)
        val gramsRange = payload.totalGrams?.takeIf(::validRange)
        val volumeRange = payload.totalVolumeMl?.takeIf(::validRange)
        val gramsFromVolume = payload.userVolumeMl ?: volumeRange?.midpoint()
        val grams = (payload.userGrams ?: gramsRange?.midpoint() ?: gramsFromVolume)
            ?.takeIf { it.isFinite() && it in 1.0..2000.0 }
        val usedVolume = payload.userGrams == null && gramsRange == null && gramsFromVolume != null
        val nutrients = listOf(kcal, protein, fat, carbs)
        val hasAnyNutrient = nutrients.any { it != null }
        val origin = when {
            payload.kind == PhotoKind.NUTRITION_LABEL && hasAnyNutrient &&
                nutrients.all { it?.origin == MeasureOrigin.LABEL } -> MeasureOrigin.LABEL
            payload.kind == PhotoKind.NUTRITION_LABEL &&
                nutrients.any { it?.origin == MeasureOrigin.ESTIMATE } -> MeasureOrigin.ESTIMATE
            payload.kind == PhotoKind.NUTRITION_LABEL -> MeasureOrigin.USER_INPUT
            hasAnyNutrient -> MeasureOrigin.ESTIMATE
            else -> MeasureOrigin.USER_INPUT
        }
        val name = (payload.names + payload.candidateNames)
            .mapNotNull { it.text.trim().takeIf(String::isNotEmpty) }
            .firstOrNull()
            ?.take(StoredRecordLimits.MAX_FOOD_NAME)
            ?.trim()
            ?.takeIf(String::isNotEmpty)
            ?: UNCONFIRMED_NAME
        val assumptions = buildList {
            when {
                origin == MeasureOrigin.LABEL -> add("标签读数按当前份量换算；请在确认前核对份量。")
                hasAnyNutrient -> add("按识别区间中值准备草稿，不是精确读数；请在确认前核对份量。")
                else -> add("营养值未识别，请在确认前补全。")
            }
            if (usedVolume) add("按 1 毫升≈1 克换算为克数记录。")
            val ranges = listOfNotNull(
                kcal?.let { "热量 ${format(it.low)}–${format(it.high)} kcal" },
                protein?.let { "蛋白质 ${format(it.low)}–${format(it.high)} g" },
                fat?.let { "脂肪 ${format(it.low)}–${format(it.high)} g" },
                carbs?.let { "碳水 ${format(it.low)}–${format(it.high)} g" },
            )
            if (ranges.isNotEmpty()) add("原始区间：${ranges.joinToString("，")}。")
            if (hasAnyNutrient && nutrients.any { it == null }) add("部分营养值未识别，请在确认前补全。")
        }
        return FoodDraft(
            date = today.toString(),
            meal = meal.name,
            name = name,
            grams = grams,
            kcal = kcal?.midpoint(),
            proteinG = protein?.midpoint(),
            fatG = fat?.midpoint(),
            carbsG = carbs?.midpoint(),
            matchedFoodId = null,
            assumptions = assumptions,
            photoOrigin = origin,
        )
    }

    private fun validRange(range: NumericRange): Boolean =
        range.low.isFinite() && range.high.isFinite() && range.low > 0.0 && range.low <= range.high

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
