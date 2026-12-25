package com.joont.loseweight.domain.photo

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * 只对模型读数做单位归一、算术换算与可信度校验；不调用模型生造或外推数值。
 * 标签：保留 printed* 原值；kJ 仅按 1 kcal = 4.184 kJ 做固定换算。
 * 实物：每个营养素必须带 low/high 区间，不能是标签点值。
 */
object PhotoNutritionEvaluator {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        classDiscriminator = "kind"
    }

    private const val KJ_PER_KCAL = 4.184
    private const val LABEL_KCAL_PER_100G_MAX = 900.0
    private const val LABEL_KCAL_PER_SERVING_MAX = 2_000.0
    private const val MACRO_PER_BASIS_MAX = 100.0
    private const val SODIUM_PER_BASIS_MAX = 40_000.0
    private const val USER_GRAMS_MIN = 1.0
    private const val USER_GRAMS_MAX = 3_000.0
    private const val USER_VOLUME_ML_MIN = 1.0
    private const val USER_VOLUME_ML_MAX = 3_000.0

    private val retakeIssues = setOf(
        PhotoIssueCode.IMAGE_BLUR,
        PhotoIssueCode.LABEL_UNREADABLE,
        PhotoIssueCode.NOT_NUTRITION_LABEL,
        PhotoIssueCode.NOT_FOOD,
        PhotoIssueCode.MODEL_REFUSED,
        PhotoIssueCode.MODEL_UNSUPPORTED_IMAGE,
    )
    private val clarificationIssues = setOf(
        PhotoIssueCode.MULTIPLE_DISHES,
        PhotoIssueCode.MIXED_DISH,
        PhotoIssueCode.MISSING_MACRO,
        PhotoIssueCode.UNKNOWN_SERVING_GRAMS,
        PhotoIssueCode.UNKNOWN_SERVING_VOLUME,
        PhotoIssueCode.SERVING_AMBIGUOUS,
        PhotoIssueCode.UNIT_AMBIGUOUS,
    )
    private val reviewIssues = setOf(
        PhotoIssueCode.IMPLAUSIBLE_VALUE,
        PhotoIssueCode.INCONSISTENT_MACROS,
        PhotoIssueCode.INVALID_GENERATED_RANGE,
        PhotoIssueCode.UNRECOGNIZED_MODEL_ISSUE,
        PhotoIssueCode.MISSING_FIELDS,
    )
    private val qualityIssues = setOf(
        PhotoIssueCode.IMAGE_BLUR,
        PhotoIssueCode.GLARE,
        PhotoIssueCode.TILT,
        PhotoIssueCode.PARTIALLY_CROPPED,
        PhotoIssueCode.OCCLUDED,
        PhotoIssueCode.LOW_CONTRAST,
        PhotoIssueCode.BLURRY_TEXT,
    )

    @OptIn(ExperimentalSerializationApi::class)
    private val payloadJson = Json { ignoreUnknownKeys = false; encodeDefaults = true; classDiscriminator = "kind" }

    fun encode(payload: PhotoNutritionPayload): String = payloadJson.encodeToString(PhotoNutritionPayload.serializer(), payload)

    fun decode(raw: String): PhotoNutritionPayload? =
        runCatching { payloadJson.decodeFromString(PhotoNutritionPayload.serializer(), raw) }.getOrNull()

    fun evaluate(
        reading: AnalysisReading,
        userGrams: Double? = null,
        userVolumeMl: Double? = null,
    ): PhotoNutritionPayload {
        val issues = reading.issues.mapNotNull { raw ->
            val code = raw.trim().uppercase().replace('-', '_').replace(' ', '_')
            PhotoIssueCode.entries.firstOrNull { it.name == code } ?: PhotoIssueCode.UNRECOGNIZED_MODEL_ISSUE
        }.toMutableSet()
        if (userGrams != null && (userGrams < USER_GRAMS_MIN || userGrams > USER_GRAMS_MAX)) {
            issues += PhotoIssueCode.IMPLAUSIBLE_VALUE
        }
        if (userVolumeMl != null && (userVolumeMl < USER_VOLUME_ML_MIN || userVolumeMl > USER_VOLUME_ML_MAX)) {
            issues += PhotoIssueCode.IMPLAUSIBLE_VALUE
        }
        val names = reading.names.map { it.copy(text = it.text.trim()) }.filter { it.text.isNotEmpty() }.distinctBy { it.text.lowercase() }
        if (names.isEmpty()) issues += PhotoIssueCode.MISSING_FIELDS
        val evaluating = Evaluator(reading, names, issues, userGrams, userVolumeMl)
        return when (reading.kind) {
            PhotoKind.NUTRITION_LABEL -> evaluating.evaluateLabel()
            PhotoKind.DISH_PHOTO -> evaluating.evaluateDish()
        }
    }

    fun parseModelResponse(raw: String, expectedKind: PhotoKind): PhotoParseResult {
        val candidate = extractPhotoObject(raw)
            ?: return PhotoParseResult.Failure(PhotoFailure.NOT_JSON)
        val obj = runCatching { json.parseToJsonElement(candidate) as? JsonObject }.getOrNull()
            ?: return PhotoParseResult.Failure(PhotoFailure.INVALID_JSON)
        val photoNode = obj["photo"] ?: obj
        if (photoNode !is JsonObject) return PhotoParseResult.Failure(PhotoFailure.MISSING_FIELDS)
        val reading = runCatching {
            json.decodeFromJsonElement(AnalysisReading.serializer(), photoNode)
        }.getOrNull() ?: return PhotoParseResult.Failure(PhotoFailure.MISSING_FIELDS)
        if (reading.kind != expectedKind) return PhotoParseResult.Failure(PhotoFailure.WRONG_KIND)
        return PhotoParseResult.Success(evaluate(reading))
    }

    /** 模型被要求只返回一个 JSON 动作；这里接受代码围栏或前后少量说明，仍要求是有效 JSON 对象。 */
    private fun extractPhotoObject(raw: String): String? {
        val trimmed = raw.trim()
        val fenced = Regex("```(?:json)?\\s*([\\s\\S]*?)```", RegexOption.IGNORE_CASE).find(trimmed)?.groupValues?.getOrNull(1)?.trim()
        if (fenced != null) return fenced.takeIf { it.startsWith("{") }
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return trimmed.substring(start, end + 1)
    }

    private class Evaluator(
        val reading: AnalysisReading,
        val names: List<NameReading>,
        val issues: MutableSet<PhotoIssueCode>,
        val userGrams: Double?,
        val userVolumeMl: Double?,
    ) {
        var confidence = reading.confidence
        var per100g: NutrientRangeSet? = null
        var per100ml: NutrientRangeSet? = null
        var total: NutrientRangeSet? = null
        var shownPortion: NumericRange? = null
        var totalGrams: NumericRange? = null
        var totalVolumeMl: NumericRange? = null
        var derivedFromUserGrams = false
        var userOutside = false
        var derivedFromUserVolumeMl = false

        fun evaluateLabel(): PhotoNutritionPayload {
            val energy = readLabelAmount(reading.kcal, PhotoIssueCode.MISSING_ENERGY, canonicalUnit = "kcal")
            if (energy == null) issues += PhotoIssueCode.MISSING_ENERGY
            val protein = readLabelAmount(reading.proteinG, PhotoIssueCode.MISSING_MACRO, "g")
            if (protein == null) issues += PhotoIssueCode.MISSING_MACRO
            val fat = readLabelAmount(reading.fatG, PhotoIssueCode.MISSING_MACRO, "g")
            if (fat == null) issues += PhotoIssueCode.MISSING_MACRO
            val carbs = readLabelAmount(reading.carbsG, PhotoIssueCode.MISSING_MACRO, "g")
            if (carbs == null) issues += PhotoIssueCode.MISSING_MACRO
            val sodium = readLabelAmount(reading.sodiumMg, null, canonicalUnit = "mg")
            val basis = when {
                reading.basis == NutrientBasis.PER_100_G &&
                    readGrams(reading.serving, canBeUnknown = true) == null &&
                    readGrams(reading.shownPortion, canBeUnknown = true) == null &&
                    (hasVolumeText(reading.serving) || hasVolumeText(reading.shownPortion)) ->
                    NutrientBasis.PER_100_ML
                else -> reading.basis
            }
            val servingGrams = readGrams(reading.serving, canBeUnknown = true)
            val servingVolume = readVolume(reading.serving, canBeUnknown = true)
            val shownGrams = readGrams(reading.shownPortion, canBeUnknown = true)
            val shownVolume = readVolume(reading.shownPortion, canBeUnknown = true)
            val baseEnergy = energy; val baseProtein = protein; val baseFat = fat; val baseCarbs = carbs; val baseSodium = sodium
            val maxEnergy = if (basis == NutrientBasis.PER_SERVING) LABEL_KCAL_PER_SERVING_MAX else LABEL_KCAL_PER_100G_MAX
            if (baseEnergy != null && (baseEnergy.value > maxEnergy || baseEnergy.value < 0)) issues += PhotoIssueCode.IMPLAUSIBLE_VALUE
            listOfNotNull(baseProtein, baseFat, baseCarbs).forEach {
                if (it.value < 0 || it.value > MACRO_PER_BASIS_MAX) issues += PhotoIssueCode.IMPLAUSIBLE_VALUE
            }
            if (baseSodium != null && (baseSodium.value < 0 || baseSodium.value > SODIUM_PER_BASIS_MAX)) {
                issues += PhotoIssueCode.IMPLAUSIBLE_VALUE
            }
            // 一致性只看标签印出的原值；模型估算的换算值不能替代原值校验。
            if (baseEnergy != null && baseProtein != null && baseFat != null && baseCarbs != null) {
                val macroEnergy = baseProtein.value * 4 + baseCarbs.value * 4 + baseFat.value * 9
                val tolerance = maxOf(25.0, macroEnergy * 0.35)
                if (macroEnergy > 0 && kotlin.math.abs(baseEnergy.value - macroEnergy) > tolerance) {
                    issues += PhotoIssueCode.INCONSISTENT_MACROS
                }
            }
            val base = labelSet(baseEnergy, baseProtein, baseFat, baseCarbs, baseSodium, MeasureOrigin.LABEL)
            val targetGrams = userGrams?.takeIf { it in USER_GRAMS_MIN..USER_GRAMS_MAX }
            val targetVolume = userVolumeMl?.takeIf { it in USER_VOLUME_ML_MIN..USER_VOLUME_ML_MAX }
            when (basis) {
                NutrientBasis.PER_100_G -> {
                    if (reading.shownPortion != null && shownGrams == null) issues += PhotoIssueCode.UNKNOWN_SERVING_GRAMS
                    per100g = base
                    val labelShown = shownGrams ?: servingGrams ?: NumericRange(100.0, 100.0, "g", MeasureOrigin.LABEL)
                    shownPortion = labelShown
                    if (targetGrams != null) {
                        total = scaleLabelSet(base, targetGrams / 100.0)
                        totalGrams = NumericRange(targetGrams, targetGrams, "g", MeasureOrigin.USER_INPUT)
                        derivedFromUserGrams = true
                    } else {
                        val default100 = reading.shownPortion == null && shownGrams == null && servingGrams == null
                        total = if (default100) {
                            base
                        } else {
                            scaleLabelSet(base, labelShown.low / 100.0).also {
                                if (labelShown.low != labelShown.high) issues += PhotoIssueCode.SERVING_AMBIGUOUS
                            }
                        }
                        totalGrams = labelShown
                    }
                }
                NutrientBasis.PER_100_ML -> {
                    if (reading.shownPortion != null && shownVolume == null) issues += PhotoIssueCode.UNKNOWN_SERVING_VOLUME
                    per100ml = base
                    val labelShown = shownVolume ?: servingVolume ?: NumericRange(100.0, 100.0, "ml", MeasureOrigin.LABEL)
                    shownPortion = labelShown
                    if (targetVolume != null) {
                        total = scaleLabelSet(base, targetVolume / 100.0)
                        totalVolumeMl = NumericRange(targetVolume, targetVolume, "ml", MeasureOrigin.USER_INPUT)
                        derivedFromUserVolumeMl = true
                    } else {
                        val default100 = reading.shownPortion == null && shownVolume == null && servingVolume == null
                        total = if (default100) {
                            base
                        } else {
                            scaleLabelSet(base, labelShown.low / 100.0).also {
                                if (labelShown.low != labelShown.high) issues += PhotoIssueCode.SERVING_AMBIGUOUS
                            }
                        }
                        totalVolumeMl = labelShown
                    }
                }
                NutrientBasis.PER_SERVING -> {
                    val useVolume = servingGrams == null &&
                        (servingVolume != null || (shownGrams == null && shownVolume != null))
                    if (useVolume) {
                        if (servingVolume == null) issues += PhotoIssueCode.UNKNOWN_SERVING_VOLUME
                        per100ml = servingVolume?.let { scaleLabelSet(base, 100.0 / it.low) }
                        val labelShown = shownVolume ?: servingVolume
                        shownPortion = labelShown
                        if (targetVolume != null) {
                            val from100 = per100ml
                            if (from100 == null) {
                                issues += PhotoIssueCode.UNKNOWN_SERVING_VOLUME
                            } else {
                                total = scaleLabelSet(from100, targetVolume / 100.0)
                                totalVolumeMl = NumericRange(targetVolume, targetVolume, "ml", MeasureOrigin.USER_INPUT)
                                derivedFromUserVolumeMl = true
                            }
                        } else {
                            if (labelShown == null) issues += PhotoIssueCode.UNKNOWN_SERVING_VOLUME
                            total = base
                            totalVolumeMl = labelShown
                        }
                    } else {
                        if (servingGrams == null) issues += PhotoIssueCode.UNKNOWN_SERVING_GRAMS
                        per100g = servingGrams?.let { scaleLabelSet(base, 100.0 / it.low) }
                        val labelShown = shownGrams ?: servingGrams
                        shownPortion = labelShown
                        if (targetGrams != null) {
                            val from100 = per100g
                            if (from100 == null) {
                                issues += PhotoIssueCode.UNKNOWN_SERVING_GRAMS
                            } else {
                                total = scaleLabelSet(from100, targetGrams / 100.0)
                                totalGrams = NumericRange(targetGrams, targetGrams, "g", MeasureOrigin.USER_INPUT)
                                derivedFromUserGrams = true
                            }
                        } else {
                            if (labelShown == null) issues += PhotoIssueCode.UNKNOWN_SERVING_GRAMS
                            total = base
                            totalGrams = labelShown
                        }
                    }
                }
            }
            return buildPayload()
        }

        fun evaluateDish(): PhotoNutritionPayload {
            if (reading.basis != NutrientBasis.PER_SERVING) issues += PhotoIssueCode.SERVING_AMBIGUOUS
            val kcal = readEstimate(reading.kcal, "kcal")
            val protein = readEstimate(reading.proteinG, "g")
            val fat = readEstimate(reading.fatG, "g")
            val carbs = readEstimate(reading.carbsG, "g")
            val sodium = readEstimate(reading.sodiumMg, "mg", optional = true)
            if (kcal == null) issues += PhotoIssueCode.MISSING_ENERGY
            if (protein == null || fat == null || carbs == null) issues += PhotoIssueCode.MISSING_MACRO
            val shown = readGrams(reading.shownPortion, canBeUnknown = false) ?: reading.shownPortion?.let {
                // 仅估计克数区间一端时无法给出区间，要求重估而不是补造端点。
                issues += PhotoIssueCode.UNKNOWN_SERVING_GRAMS
                null
            }
            if (shown == null) issues += PhotoIssueCode.UNKNOWN_SERVING_GRAMS
            shownPortion = shown
            val estimates = NutrientRangeSet(kcal, protein, fat, carbs, sodium)
            val midGrams = shown?.let { (it.low + it.high) / 2.0 }
            val energyCheckGrams = shown?.high ?: 100.0
            if (kcal != null) {
                if (kcal.low <= 0) issues += PhotoIssueCode.IMPLAUSIBLE_VALUE
                if (kcal.high / energyCheckGrams * 100.0 > LABEL_KCAL_PER_100G_MAX) issues += PhotoIssueCode.IMPLAUSIBLE_VALUE
            }
            listOfNotNull(protein, fat, carbs).forEach {
                if (it.high / energyCheckGrams * 100.0 > MACRO_PER_BASIS_MAX) issues += PhotoIssueCode.IMPLAUSIBLE_VALUE
            }
            if (sodium != null && sodium.high / energyCheckGrams * 100.0 > SODIUM_PER_BASIS_MAX) {
                issues += PhotoIssueCode.IMPLAUSIBLE_VALUE
            }
            if (kcal != null && protein != null && fat != null && carbs != null) {
                val km = (kcal.low + kcal.high) / 2.0
                val pm = (protein.low + protein.high) / 2.0
                val fm = (fat.low + fat.high) / 2.0
                val cm = (carbs.low + carbs.high) / 2.0
                val macroEnergy = pm * 4 + cm * 4 + fm * 9
                if (km > 0 && (km < macroEnergy * 0.4 || km > macroEnergy * 1.9 + 150)) {
                    issues += PhotoIssueCode.INCONSISTENT_MACROS
                }
            }
            if (midGrams != null) {
                per100g = scaleEstimateSet(estimates, 100.0 / midGrams, MeasureOrigin.ESTIMATE)
            }
            val target = userGrams?.takeIf { it in USER_GRAMS_MIN..USER_GRAMS_MAX }
            if (target != null && shown != null && midGrams != null && kcal != null && protein != null && fat != null && carbs != null) {
                total = scaleEstimateSet(estimates, target / midGrams, MeasureOrigin.ESTIMATE)
                totalGrams = NumericRange(target, target, "g", MeasureOrigin.USER_INPUT)
                derivedFromUserGrams = true
                if (target < shown.low || target > shown.high) {
                    userOutside = true
                    issues += PhotoIssueCode.USER_GRAMS_OUTSIDE_ESTIMATE
                }
            } else if (userGrams == null && kcal != null && protein != null && fat != null && carbs != null && shown != null) {
                total = estimates
                totalGrams = shown
            }
            return buildPayload()
        }

        private fun buildPayload(): PhotoNutritionPayload {
            val clarification = issues.any { it in clarificationIssues } || names.isEmpty() || total?.kcal == null
            val review = issues.any { it in reviewIssues }
            val retake = issues.any { it in retakeIssues } ||
                (reading.kind == PhotoKind.NUTRITION_LABEL && PhotoIssueCode.MISSING_ENERGY in issues)
            val hasQualityIssue = issues.any { it in qualityIssues }
            val mustBeLow = review || userOutside || retake || confidence == ReadingConfidence.LOW
            if (mustBeLow) {
                confidence = ReadingConfidence.LOW
            } else if ((hasQualityIssue || clarification || confidence == ReadingConfidence.MEDIUM) && confidence == ReadingConfidence.HIGH) {
                confidence = ReadingConfidence.MEDIUM
            }
            val status = when {
                retake -> PhotoStatus.NEEDS_RETAKE
                clarification -> PhotoStatus.NEEDS_CLARIFICATION
                review -> PhotoStatus.NEEDS_REVIEW
                else -> PhotoStatus.ANALYZED
            }
            val candidates = if (reading.kind == PhotoKind.DISH_PHOTO && issues.any {
                    it == PhotoIssueCode.MULTIPLE_DISHES || it == PhotoIssueCode.MIXED_DISH
                }) names.takeIf { it.size > 1 } ?: emptyList() else emptyList()
            return PhotoNutritionPayload(
                status = status,
                kind = reading.kind,
                names = names,
                reading = reading,
                per100g = if (status == PhotoStatus.NEEDS_RETAKE) null else per100g,
                per100ml = if (status == PhotoStatus.NEEDS_RETAKE) null else per100ml,
                total = if (status == PhotoStatus.NEEDS_RETAKE) null else total,
                shownPortion = shownPortion,
                totalGrams = totalGrams,
                totalVolumeMl = totalVolumeMl,
                userGrams = userGrams?.takeIf { it in USER_GRAMS_MIN..USER_GRAMS_MAX },
                derivedFromUserGrams = derivedFromUserGrams,
                userGramsOutsideEstimate = userOutside,
                userVolumeMl = userVolumeMl?.takeIf { it in USER_VOLUME_ML_MIN..USER_VOLUME_ML_MAX },
                derivedFromUserVolumeMl = derivedFromUserVolumeMl,
                confidence = confidence,
                issues = issues.toList(),
                assumptions = reading.assumptions.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
                candidateNames = candidates,
            )
        }

        private data class LabelPoint(val value: Double, val origin: MeasureOrigin)

        private fun readLabelAmount(amount: AmountReading?, missingIssue: PhotoIssueCode?, canonicalUnit: String): LabelPoint? {
            when (amount) {
                null, is AmountReading.Unknown -> return null
                is AmountReading.Estimate -> {
                    issues += PhotoIssueCode.UNIT_AMBIGUOUS
                    return null
                }
                is AmountReading.Label -> {
                    val printedUnit = normalizeUnit(amount.printedUnit)
                    val printedValue = amount.printedValue?.takeIf { it.isFinite() && it >= 0 }
                    val printedIsRaw = !amount.printedText.isNullOrBlank() || amount.printedValue != null || !amount.printedUnit.isNullOrBlank()
                    if (printedIsRaw && printedValue == null) {
                        // 有印刷原文却读不出数值：不拿模型自填 value 冒充标签原值。
                        issues += if (missingIssue != null) missingIssue else PhotoIssueCode.UNIT_AMBIGUOUS
                        return null
                    }
                    val value: Double
                    if (printedValue != null) {
                        value = when {
                            canonicalUnit == "kcal" && printedUnit in setOf("kj", "千焦") -> printedValue / KJ_PER_KCAL
                            printedUnit == canonicalUnit -> printedValue
                            canonicalUnit == "g" && printedUnit == "mg" -> printedValue / 1000.0
                            canonicalUnit == "mg" && printedUnit == "g" -> printedValue * 1000.0
                            printedUnit == null -> {
                                issues += PhotoIssueCode.UNIT_AMBIGUOUS
                                return null
                            }
                            else -> {
                                issues += PhotoIssueCode.UNIT_AMBIGUOUS
                                return null
                            }
                        }
                    } else {
                        val v = amount.value?.takeIf { it.isFinite() && it >= 0 } ?: return null
                        if (normalizeUnit(amount.unit) != canonicalUnit) {
                            issues += PhotoIssueCode.UNIT_AMBIGUOUS
                            return null
                        }
                        value = v
                    }
                    if (!value.isFinite() || value < 0) {
                        issues += PhotoIssueCode.IMPLAUSIBLE_VALUE
                        return null
                    }
                    return LabelPoint(value, MeasureOrigin.LABEL)
                }
            }
        }

        private fun readEstimate(amount: AmountReading?, canonicalUnit: String, optional: Boolean = false): NumericRange? {
            when (amount) {
                null, is AmountReading.Unknown -> {
                    if (!optional) issues += PhotoIssueCode.MISSING_MACRO
                    return null
                }
                is AmountReading.Label -> {
                    issues += PhotoIssueCode.UNIT_AMBIGUOUS
                    return null
                }
                is AmountReading.Estimate -> {
                    val low = amount.low; val high = amount.high
                    if (low == null || high == null || !low.isFinite() || !high.isFinite() || low < 0 || high < low) {
                        issues += PhotoIssueCode.IMPLAUSIBLE_VALUE
                        return null
                    }
                    if (normalizeUnit(amount.unit) != canonicalUnit) {
                        issues += PhotoIssueCode.UNIT_AMBIGUOUS
                        return null
                    }
                    if (low == high) {
                        // 估算值不能伪装成精确点值；提示模型给区间，交由校验降级。
                        issues += PhotoIssueCode.IMPLAUSIBLE_VALUE
                        return null
                    }
                    return NumericRange(low, high, canonicalUnit, MeasureOrigin.ESTIMATE)
                }
            }
        }

        private fun readGrams(serving: ServingReading?, canBeUnknown: Boolean): NumericRange? {
            if (serving == null) return null
            val low = serving.gramsLow; val high = serving.gramsHigh
            if (low == null || high == null) {
                if (!canBeUnknown) issues += PhotoIssueCode.UNKNOWN_SERVING_GRAMS
                return null
            }
            if (!low.isFinite() || !high.isFinite() || low <= 0 || high < low || high > USER_GRAMS_MAX) {
                issues += PhotoIssueCode.IMPLAUSIBLE_VALUE
                return null
            }
            val origin = when (serving.origin) {
                MeasureOrigin.LABEL -> MeasureOrigin.LABEL
                else -> MeasureOrigin.ESTIMATE
            }
            return NumericRange(low, high, "g", origin)
        }

        private fun readVolume(serving: ServingReading?, canBeUnknown: Boolean): NumericRange? {
            if (serving == null) return null
            val fromDescription = volumeFromDescription(serving.description)
            val low = serving.volumeMlLow ?: fromDescription?.first
            val high = serving.volumeMlHigh ?: fromDescription?.second
            if (low == null || high == null) {
                if (!canBeUnknown) issues += PhotoIssueCode.UNKNOWN_SERVING_VOLUME
                return null
            }
            if (!low.isFinite() || !high.isFinite() || low <= 0 || high < low || high > USER_VOLUME_ML_MAX) {
                issues += PhotoIssueCode.IMPLAUSIBLE_VALUE
                return null
            }
            val origin = when (serving.origin) {
                MeasureOrigin.LABEL -> MeasureOrigin.LABEL
                else -> MeasureOrigin.ESTIMATE
            }
            return NumericRange(low, high, "ml", origin)
        }

        private fun hasVolumeText(serving: ServingReading?): Boolean {
            val text = serving?.description ?: return false
            return text.contains("毫升") || Regex("""(?i)\bml\b""").containsMatchIn(text)
        }

        private fun volumeFromDescription(description: String?): Pair<Double, Double>? {
            if (description.isNullOrBlank()) return null
            val values = Regex("""(\d+(?:\.\d+)?)\s*(?:ml|毫升)""", RegexOption.IGNORE_CASE)
                .findAll(description)
                .mapNotNull { it.groupValues[1].toDoubleOrNull() }
                .distinct()
                .toList()
            return when (values.size) {
                1 -> values.single().let { it to it }
                2 -> values.min() to values.max()
                else -> null
            }
        }

        private fun normalizeUnit(raw: String?): String? = raw?.trim()?.lowercase()?.replace(" ", "")?.let {
            when (it) {
                "kcal", "千卡", "大卡" -> "kcal"
                "kj", "千焦" -> "kj"
                "g", "克" -> "g"
                "mg", "毫克" -> "mg"
                "ml", "毫升" -> "ml"
                else -> it
            }
        }

        private fun labelSet(
            kcal: LabelPoint?,
            protein: LabelPoint?,
            fat: LabelPoint?,
            carbs: LabelPoint?,
            sodium: LabelPoint?,
            origin: MeasureOrigin,
        ): NutrientRangeSet = NutrientRangeSet(
            kcal = kcal?.let { NumericRange(it.value, it.value, "kcal", origin) },
            proteinG = protein?.let { NumericRange(it.value, it.value, "g", origin) },
            fatG = fat?.let { NumericRange(it.value, it.value, "g", origin) },
            carbsG = carbs?.let { NumericRange(it.value, it.value, "g", origin) },
            sodiumMg = sodium?.let { NumericRange(it.value, it.value, "mg", origin) },
        )

        private fun scaleLabelSet(set: NutrientRangeSet, factor: Double): NutrientRangeSet = NutrientRangeSet(
            kcal = set.kcal?.scaled(factor),
            proteinG = set.proteinG?.scaled(factor),
            fatG = set.fatG?.scaled(factor),
            carbsG = set.carbsG?.scaled(factor),
            sodiumMg = set.sodiumMg?.scaled(factor),
        )

        private fun scaleEstimateSet(set: NutrientRangeSet, factor: Double, origin: MeasureOrigin): NutrientRangeSet = NutrientRangeSet(
            kcal = set.kcal?.scaled(factor, origin),
            proteinG = set.proteinG?.scaled(factor, origin),
            fatG = set.fatG?.scaled(factor, origin),
            carbsG = set.carbsG?.scaled(factor, origin),
            sodiumMg = set.sodiumMg?.scaled(factor, origin),
        )

        private fun NumericRange.scaled(factor: Double, origin: MeasureOrigin = this.origin): NumericRange =
            NumericRange(low * factor, high * factor, unit, origin)
    }
}
