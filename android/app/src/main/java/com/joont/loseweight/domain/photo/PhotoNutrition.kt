package com.joont.loseweight.domain.photo

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class PhotoKind { NUTRITION_LABEL, DISH_PHOTO }

@Serializable
enum class NutrientBasis { PER_100_G, PER_100_ML, PER_SERVING }

@Serializable
enum class MeasureOrigin { LABEL, USER_INPUT, ESTIMATE }

@Serializable
enum class ReadingConfidence { HIGH, MEDIUM, LOW }

@Serializable
enum class PhotoStatus { ANALYZED, NEEDS_REVIEW, NEEDS_CLARIFICATION, NEEDS_RETAKE }

@Serializable
enum class PhotoIssueCode {
    IMAGE_BLUR,
    GLARE,
    TILT,
    PARTIALLY_CROPPED,
    OCCLUDED,
    LOW_CONTRAST,
    BLURRY_TEXT,
    LABEL_UNREADABLE,
    NOT_NUTRITION_LABEL,
    NOT_FOOD,
    MULTIPLE_DISHES,
    MIXED_DISH,
    MISSING_ENERGY,
    MISSING_MACRO,
    UNKNOWN_SERVING_GRAMS,
    UNKNOWN_SERVING_VOLUME,
    SERVING_AMBIGUOUS,
    UNIT_AMBIGUOUS,
    IMPLAUSIBLE_VALUE,
    INCONSISTENT_MACROS,
    MODEL_REFUSED,
    MODEL_UNSUPPORTED_IMAGE,
    UNRECOGNIZED_MODEL_ISSUE,
    INVALID_GENERATED_RANGE,
    USER_GRAMS_OUTSIDE_ESTIMATE,
    MISSING_FIELDS,
}

@Serializable
enum class PhotoFailure {
    NOT_JSON,
    INVALID_JSON,
    MISSING_FIELDS,
    WRONG_KIND,
}

@Serializable
data class NameReading(val text: String, val language: String? = null)

@Serializable
data class ServingReading(
    val description: String? = null,
    val gramsLow: Double? = null,
    val gramsHigh: Double? = null,
    val origin: MeasureOrigin? = null,
    val volumeMlLow: Double? = null,
    val volumeMlHigh: Double? = null,
)

/** 模型一次识别返回的读数。标签用 Label 保存印在包装上的原值；实物只能用 Estimate。 */
@Serializable
sealed interface AmountReading {
    @Serializable
    @SerialName("label")
    data class Label(
        val value: Double? = null,
        val unit: String,
        val printedText: String? = null,
        val printedValue: Double? = null,
        val printedUnit: String? = null,
    ) : AmountReading

    @Serializable
    @SerialName("estimate")
    data class Estimate(
        val low: Double? = null,
        val high: Double? = null,
        val unit: String,
        val note: String? = null,
    ) : AmountReading

    @Serializable
    @SerialName("unknown")
    data class Unknown(val unit: String) : AmountReading
}

@Serializable
data class AnalysisReading(
    val kind: PhotoKind,
    val names: List<NameReading> = emptyList(),
    val basis: NutrientBasis,
    val serving: ServingReading? = null,
    val shownPortion: ServingReading? = null,
    val kcal: AmountReading? = null,
    val proteinG: AmountReading? = null,
    val fatG: AmountReading? = null,
    val carbsG: AmountReading? = null,
    val sodiumMg: AmountReading? = null,
    val confidence: ReadingConfidence = ReadingConfidence.LOW,
    val issues: List<String> = emptyList(),
    val assumptions: List<String> = emptyList(),
)

@Serializable
data class NumericRange(
    val low: Double,
    val high: Double,
    val unit: String,
    val origin: MeasureOrigin,
)

@Serializable
data class NutrientRangeSet(
    val kcal: NumericRange? = null,
    val proteinG: NumericRange? = null,
    val fatG: NumericRange? = null,
    val carbsG: NumericRange? = null,
    val sodiumMg: NumericRange? = null,
)

/** 统一营养结果。标签与实物共用；total 为当前份量（或用户改填克数/毫升后）的入账区间。 */
@Serializable
data class PhotoNutritionPayload(
    val status: PhotoStatus,
    val kind: PhotoKind,
    val names: List<NameReading> = emptyList(),
    val reading: AnalysisReading? = null,
    val per100g: NutrientRangeSet? = null,
    val per100ml: NutrientRangeSet? = null,
    val total: NutrientRangeSet? = null,
    val shownPortion: NumericRange? = null,
    val totalGrams: NumericRange? = null,
    val totalVolumeMl: NumericRange? = null,
    val userGrams: Double? = null,
    val derivedFromUserGrams: Boolean = false,
    val userGramsOutsideEstimate: Boolean = false,
    val userVolumeMl: Double? = null,
    val derivedFromUserVolumeMl: Boolean = false,
    val confidence: ReadingConfidence = ReadingConfidence.LOW,
    val issues: List<PhotoIssueCode> = emptyList(),
    val assumptions: List<String> = emptyList(),
    val candidateNames: List<NameReading> = emptyList(),
) {
    val hasLabelOrigin: Boolean
        get() = total?.let { set ->
            listOfNotNull(set.kcal, set.proteinG, set.fatG, set.carbsG, set.sodiumMg)
                .any { it.origin == MeasureOrigin.LABEL }
        } ?: false
}

sealed interface PhotoParseResult {
    data class Success(val payload: PhotoNutritionPayload) : PhotoParseResult
    data class Failure(val reason: PhotoFailure) : PhotoParseResult
}
