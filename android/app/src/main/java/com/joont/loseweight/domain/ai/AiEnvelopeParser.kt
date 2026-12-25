package com.joont.loseweight.domain.ai

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import com.joont.loseweight.domain.model.MealType
import com.joont.loseweight.domain.photo.AnalysisReading
import com.joont.loseweight.domain.photo.MeasureOrigin
import com.joont.loseweight.domain.photo.PhotoNutritionEvaluator
import com.joont.loseweight.domain.rules.StoredRecordLimits
import kotlin.math.roundToInt

object AiEnvelopeParser {
    private val json = Json { ignoreUnknownKeys = true }
    private val photoJson = Json { ignoreUnknownKeys = true; classDiscriminator = "kind" }

    fun parseStored(raw: String): AiStoredDecodeResult = AiStoredEnvelopeCodec.decode(raw)

    fun parse(
        raw: String,
        fallbackInsightTask: AiInsightTask? = null,
    ): AiParseResult {
        val payload = stripFence(raw.trim())
        val root = runCatching { json.parseToJsonElement(payload) as? JsonObject }.getOrNull()
            ?: return AiParseResult.Failure("AI 返回的不是有效 JSON")
        val text = (root.string("text") ?: root.string("content"))?.trim().orEmpty()
        val draftArray = root.draftArray()
        val rawKind = root.string("kind")?.trim()
        val declaredKind = rawKind?.toResponseKindOrNull()
        val kind = when {
            draftArray != null && draftArray.isNotEmpty() &&
                (declaredKind == null || declaredKind == AiResponseKind.ANSWER || declaredKind == AiResponseKind.CLARIFICATION) ->
                AiResponseKind.RECORD_DRAFTS
            declaredKind != null -> declaredKind
            rawKind == null && root["insight"] is JsonObject -> AiResponseKind.INSIGHT
            else -> null
        } ?: return AiParseResult.Failure("未知的 AI 返回类型")
        if (kind == AiResponseKind.RECORD_DRAFTS) {
            val drafts = draftArray ?: return AiParseResult.Failure("缺少记录草稿")
            val display = text.ifBlank { "已识别到记录，请确认后记录" }
            return parseDrafts(drafts, display)
        }
        if (kind == AiResponseKind.PHOTO_NUTRITION) return parsePhoto(root, text)
        if (text.isBlank() && kind != AiResponseKind.INSIGHT) {
            return AiParseResult.Failure("AI 返回缺少说明文字")
        }
        return when (kind) {
            AiResponseKind.ANSWER -> AiParseResult.Success(AiEnvelope(kind, text))
            AiResponseKind.CLARIFICATION -> {
                val question = root.string("clarification")?.trim().orEmpty()
                val key = root.string("key")?.trim()?.uppercase()?.takeIf(String::isNotBlank)
                val task = root.string("task")?.trim()?.uppercase()?.let { raw ->
                    enumValues<AiInsightTask>().firstOrNull { it.name == raw }
                }
                if (question.isBlank() && key != LOCAL_DATA_REQUIRED_KEY) {
                    AiParseResult.Failure("澄清问题为空")
                } else {
                    AiParseResult.Success(
                        AiEnvelope(
                            kind = kind,
                            text = text,
                            clarification = question.takeIf(String::isNotBlank),
                            clarificationKey = key,
                            clarificationTask = task,
                        ),
                    )
                }
            }
            AiResponseKind.SAFETY_BOUNDARY -> {
                val safety = root.string("safety")?.trim().orEmpty()
                if (safety.isBlank()) AiParseResult.Failure("安全边界缺少原因")
                else AiParseResult.Success(AiEnvelope(kind, text, safety = safety))
            }
            AiResponseKind.OUT_OF_SCOPE -> AiParseResult.Success(AiEnvelope(kind, text))
            AiResponseKind.RECORD_DRAFTS -> parseDrafts(draftArray ?: JsonArray(emptyList()), text)
            AiResponseKind.DISH_ESTIMATE -> parseDish(root, text)
            AiResponseKind.PHOTO_NUTRITION -> parsePhoto(root, text)
            AiResponseKind.INSIGHT -> parseInsight(root, text, fallbackInsightTask)
        }
    }

    private fun parsePhoto(root: JsonObject, text: String): AiParseResult {
        val node = root["photo"] as? JsonObject ?: return AiParseResult.Failure("缺少照片识别结果")
        val readingNode = node["reading"] as? JsonObject ?: return AiParseResult.Failure("照片识别结果字段不完整")
        val reading = runCatching { photoJson.decodeFromJsonElement(AnalysisReading.serializer(), readingNode) }.getOrNull()
            ?: return AiParseResult.Failure("照片识别结果字段不完整")
        return AiParseResult.Success(
            AiEnvelope(
                kind = AiResponseKind.PHOTO_NUTRITION,
                text = text.trim().ifBlank { "已完成识别，请核对下方结果。" },
                photo = PhotoNutritionEvaluator.evaluate(reading),
            ),
        )
    }

    private fun parseInsight(
        root: JsonObject,
        text: String,
        fallbackTask: AiInsightTask?,
    ): AiParseResult {
        if (root.containsForbiddenInsightField()) {
            return AiParseResult.Failure("AI 总结包含页面路由或动作字段")
        }
        val insightObject = root["insight"] as? JsonObject
            ?: root["advice"] as? JsonObject
            ?: root["recommendation"] as? JsonObject
            ?: root.takeIf { it.hasFlatInsightFields() }
            ?: return AiParseResult.Failure("缺少 AI 总结")
        val taskRaw = insightObject.string("task")?.trim()?.uppercase()
        val task = taskRaw?.let { raw ->
            enumValues<AiInsightTask>().firstOrNull { it.name == raw }
        } ?: fallbackTask ?: return AiParseResult.Failure("未知的 AI 总结任务")
        val focusRaw = insightObject.string("nextStepFocus")?.trim()
        val focus = focusRaw?.uppercase()?.let { raw ->
            enumValues<NextStepFocus>().firstOrNull { it.name == raw }
        }
        val primaryObject = insightObject["primary"] as? JsonObject
            ?: insightObject.takeIf { it.hasInsightSuggestionFields() }
        val primary = parseInsightSuggestion(primaryObject, task)
            ?: return AiParseResult.Failure("主建议无效")
        val alternativesRaw = insightObject["alternatives"]
        val alternativesArray = when (alternativesRaw) {
            null -> JsonArray(emptyList())
            is JsonArray -> alternativesRaw
            else -> JsonArray(emptyList())
        }
        val alternatives = alternativesArray.take(10).mapNotNull { element ->
            parseInsightSuggestion(element as? JsonObject, task)
        }
        return AiParseResult.Success(
            AiEnvelope(
                kind = AiResponseKind.INSIGHT,
                text = text.ifBlank { primary.title },
                insight = AiInsight(
                    task = task,
                    primary = primary,
                    alternatives = alternatives,
                    nextStepFocus = focus.takeIf { task == AiInsightTask.NEXT_STEP },
                ),
            ),
        )
    }

    private fun parseInsightSuggestion(
        item: JsonObject?,
        task: AiInsightTask,
    ): AiInsightSuggestion? {
        item ?: return null
        val title = item.firstString("title", "heading").orEmpty()
        val body = item.firstString("bodyMarkdown", "body", "detail", "description").orEmpty()
        val evidenceIds = item.stringArray("evidenceIds", "evidence_ids", "evidence")
            .map { it.trim() }
            .filter(String::isNotBlank)
            .take(10)
        if (title.isBlank() || body.isBlank()) return null
        val candidateRaw = item["foodCandidateId"]
        val candidateId = when (candidateRaw) {
            null -> null
            is JsonPrimitive -> if (candidateRaw.isString) candidateRaw.content.trim().takeIf(String::isNotBlank) else null
            else -> null
        }
        return AiInsightSuggestion(
            title = title,
            bodyMarkdown = body,
            evidenceIds = evidenceIds,
            foodCandidateId = candidateId.takeIf { task == AiInsightTask.NEXT_MEAL },
        )
    }

    internal fun parseDrafts(array: JsonArray, text: String): AiParseResult {
        if (array.isEmpty()) return AiParseResult.Failure("记录草稿为空")
        val drafts = array.map { element ->
            val item = element as? JsonObject ?: return AiParseResult.Failure("记录草稿格式错误")
            when (item.string("type")?.trim()?.uppercase()) {
                "FOOD", "MEAL", "FOOD_ITEM" -> {
                    val nestedItems = item.itemObjects()
                    val name = item.string("name")?.trim().orEmpty().ifBlank {
                        val names = nestedItems.mapNotNull { it.string("name")?.trim()?.takeIf(String::isNotBlank) }
                        when (names.size) {
                            0 -> ""
                            1 -> names.first()
                            else -> "${names.first()}等${names.size}种"
                        }
                    }
                    if (name.isBlank()) return AiParseResult.Failure("食物名称为空")
                    if (name.length > StoredRecordLimits.MAX_FOOD_NAME) {
                        return AiParseResult.Failure("食物名称过长（最多 ${StoredRecordLimits.MAX_FOOD_NAME} 字）")
                    }
                    val grams = item.number("grams") ?: item.number("amountGrams") ?: item.number("weightGrams") ?: item.itemGrams()
                    if (grams != null && grams !in 1.0..2000.0) return AiParseResult.Failure("食物克数超出范围")
                    val kcal = item.nutritionNumber("kcal", "calories", "energyKcal", "estimatedKcal")
                    if (kcal != null && kcal !in 0.0..5000.0) return AiParseResult.Failure("热量超出范围")
                    val protein = item.nutritionNumber("proteinG", "protein", "protein_g", "estimatedProteinG")?.also {
                        if (it !in 0.0..1000.0) return AiParseResult.Failure("蛋白质超出范围")
                    }
                    val fat = item.nutritionNumber("fatG", "fat", "fat_g", "estimatedFatG")?.also {
                        if (it !in 0.0..1000.0) return AiParseResult.Failure("脂肪超出范围")
                    }
                    val carbs = item.nutritionNumber("carbsG", "carbs", "carbs_g", "carbohydrates", "carbohydratesG", "estimatedCarbsG")?.also {
                        if (it !in 0.0..1000.0) return AiParseResult.Failure("碳水超出范围")
                    }
                    FoodDraft(
                        date = item.normalizeDate(),
                        meal = item.string("meal")?.let { raw -> MealType.fromAiValue(raw)?.name ?: raw },
                        name = name,
                        grams = grams,
                        kcal = kcal,
                        proteinG = protein,
                        fatG = fat,
                        carbsG = carbs,
                        matchedFoodId = item.string("matchedFoodId"),
                        assumptions = item.strings("assumptions"),
                        photoOrigin = item.string("photoOrigin")?.let { raw ->
                            MeasureOrigin.entries.firstOrNull { it.name == raw }
                        },
                    )
                }
                "WEIGHT", "BODY_WEIGHT" -> {
                    val kg = item.number("kg") ?: item.number("valueKg") ?: item.number("weightKg")
                        ?: return AiParseResult.Failure("体重缺失")
                    if (kg !in 20.0..300.0) return AiParseResult.Failure("体重超出范围")
                    WeightDraft(item.normalizeDate(), kg, item.string("note"))
                }
                "WATER", "WATER_INTAKE", "WATER_LOG", "WATER_RECORD", "DRINK", "HYDRATION", "饮水", "喝水", "水" -> {
                    val measure = item.waterMeasure() ?: return AiParseResult.Failure("饮水量缺失")
                    val unit = (measure.unit ?: item.string("unit")).orEmpty().trim().lowercase()
                    val ml = if (unit in setOf("l", "liter", "litre", "升")) {
                        (measure.amount * 1000.0).roundToInt()
                    } else {
                        measure.amount.roundToInt()
                    }
                    if (ml !in 50..1000) return AiParseResult.Failure("饮水量超出范围")
                    WaterDraft(item.normalizeDate(), ml)
                }
                "EXERCISE", "WORKOUT", "ACTIVITY" -> {
                    val name = item.string("name")?.trim().orEmpty()
                    val duration = item.int("durationMin") ?: return AiParseResult.Failure("运动时长缺失")
                    if (name.isBlank() || duration !in StoredRecordLimits.EXERCISE_DURATION_MIN) return AiParseResult.Failure("运动草稿无效")
                    if (name.length > StoredRecordLimits.MAX_FOOD_NAME) {
                        return AiParseResult.Failure("运动名称过长（最多 ${StoredRecordLimits.MAX_FOOD_NAME} 字）")
                    }
                    val manual = item.int("manualKcal")
                    if (manual != null && manual !in 1..3000) return AiParseResult.Failure("运动消耗超出范围")
                    ExerciseDraft(
                        date = item.normalizeDate(),
                        typeId = item.string("typeId"),
                        name = name,
                        durationMin = duration,
                        intensity = item.string("intensity"),
                        manualKcal = manual,
                        note = item.string("note"),
                    )
                }
                else -> return AiParseResult.Failure("未知记录草稿类型")
            }
        }
        return AiParseResult.Success(AiEnvelope(AiResponseKind.RECORD_DRAFTS, text, drafts = drafts))
    }

    internal fun parseDish(root: JsonObject, text: String): AiParseResult {
        val dish = root["dish"] as? JsonObject ?: return AiParseResult.Failure("缺少菜品草稿")
        val name = dish.string("name")?.trim().orEmpty()
        if (name.isBlank()) return AiParseResult.Failure("菜品名称为空")
        if (name.length > StoredRecordLimits.MAX_FOOD_NAME) {
            return AiParseResult.Failure("菜品名称过长（最多 ${StoredRecordLimits.MAX_FOOD_NAME} 字）")
        }
        val servingLabel = dish.string("servingLabel")?.trim()?.takeIf(String::isNotEmpty)
        if (servingLabel != null && servingLabel.length > StoredRecordLimits.MAX_PORTION_LABEL) {
            return AiParseResult.Failure("份量名称过长（最多 ${StoredRecordLimits.MAX_PORTION_LABEL} 字）")
        }
        val componentArray = dish["components"] as? JsonArray ?: JsonArray(emptyList())
        if (componentArray.isEmpty()) return AiParseResult.Failure("缺少菜品组成")
        val components = componentArray.map { element ->
            val item = element as? JsonObject ?: return AiParseResult.Failure("菜品组成格式错误")
            val componentName = item.string("name")?.trim().orEmpty()
            if (componentName.isBlank()) return AiParseResult.Failure("配料名称为空")
            if (componentName.length > StoredRecordLimits.MAX_FOOD_NAME) {
                return AiParseResult.Failure("配料名称过长（最多 ${StoredRecordLimits.MAX_FOOD_NAME} 字）")
            }
            val grams = item.number("grams")
            if (grams != null && grams !in 0.1..5000.0) return AiParseResult.Failure("配料克数超出范围")
            listOf("estimatedKcalPer100g", "estimatedProteinPer100g", "estimatedFatPer100g", "estimatedCarbsPer100g")
                .forEach { field ->
                    val value = item.number(field)
                    if (value != null && value !in 0.0..1000.0) return AiParseResult.Failure("配料营养超出范围")
                }
            RecipeComponentDraft(
                name = componentName,
                grams = grams,
                matchedFoodId = item.string("matchedFoodId"),
                estimatedKcalPer100g = item.number("estimatedKcalPer100g"),
                estimatedProteinPer100g = item.number("estimatedProteinPer100g"),
                estimatedFatPer100g = item.number("estimatedFatPer100g"),
                estimatedCarbsPer100g = item.number("estimatedCarbsPer100g"),
            )
        }
        val min = dish.number("kcalMin")
        val max = dish.number("kcalMax")
        if (min != null && min !in 0.0..5000.0) return AiParseResult.Failure("热量下限超出范围")
        if (max != null && max !in 0.0..5000.0) return AiParseResult.Failure("热量上限超出范围")
        if (min != null && max != null && min > max) return AiParseResult.Failure("热量范围顺序错误")
        return AiParseResult.Success(
            AiEnvelope(
                AiResponseKind.DISH_ESTIMATE,
                text,
                dish = DishEstimateDraft(
                    name = name,
                    meal = dish.string("meal"),
                    servingLabel = servingLabel,
                    servingGrams = dish.number("servingGrams"),
                    totalGrams = dish.number("totalGrams"),
                    components = components,
                    kcalMin = min,
                    kcalMax = max,
                    proteinG = dish.number("proteinG"),
                    fatG = dish.number("fatG"),
                    carbsG = dish.number("carbsG"),
                    assumptions = dish.strings("assumptions"),
                    confidence = dish.string("confidence")?.uppercase() ?: "LOW",
                    followUpQuestion = dish.string("followUpQuestion"),
                ),
            ),
        )
    }

    private fun stripFence(text: String): String {
        if (!text.startsWith("```")) return text
        val firstNewline = text.indexOf('\n')
        val lastFence = text.lastIndexOf("```")
        return if (firstNewline >= 0 && lastFence > firstNewline) text.substring(firstNewline + 1, lastFence).trim() else text
    }

    private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
    private fun JsonObject.firstString(vararg keys: String): String? = keys.firstNotNullOfOrNull { key ->
        string(key)?.trim()?.takeIf(String::isNotBlank)
    }
    private fun JsonObject.stringArray(vararg keys: String): List<String> {
        val array = keys.firstNotNullOfOrNull { key -> this[key] as? JsonArray } ?: return emptyList()
        return array.mapNotNull { (it as? JsonPrimitive)?.takeIf(JsonPrimitive::isString)?.content }
    }
    private fun JsonObject.hasInsightSuggestionFields(): Boolean =
        firstString("title", "heading") != null && firstString("bodyMarkdown", "body", "detail", "description") != null
    private fun JsonObject.hasFlatInsightFields(): Boolean =
        string("task") != null || this["primary"] is JsonObject || hasInsightSuggestionFields()
    private fun JsonObject.number(key: String): Double? = (this[key] as? JsonPrimitive)?.doubleOrNull?.takeIf { it.isFinite() }
    private fun JsonObject.int(key: String): Int? {
        val primitive = this[key] as? JsonPrimitive ?: return null
        return primitive.intOrNull ?: primitive.doubleOrNull?.takeIf { it % 1.0 == 0.0 }?.roundToInt()
    }
    private fun JsonObject.strings(key: String): List<String> =
        (this[key] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content }.orEmpty()
    private fun JsonObject.containsForbiddenInsightField(): Boolean = entries.any { (rawKey, value) ->
        val key = rawKey.trim().lowercase()
        val compact = key.replace("_", "").replace("-", "")
        val forbidden = key in FORBIDDEN_INSIGHT_KEYS ||
            compact in FORBIDDEN_COMPACT_INSIGHT_KEYS ||
            key.startsWith("open_") ||
            key.startsWith("open-")
        forbidden || when (value) {
            is JsonObject -> value.containsForbiddenInsightField()
            is JsonArray -> value.any { element -> element is JsonObject && element.containsForbiddenInsightField() }
            else -> false
        }
    }
    private fun JsonObject.itemGrams(): Double? {
        val items = itemObjects()
        val grams = items.mapNotNull { item ->
            item.number("amountGrams") ?: item.number("grams")
        }
        return grams.takeIf { it.isNotEmpty() }?.sum()
    }
    private fun JsonObject.itemObjects(): List<JsonObject> =
        (this["items"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
    private fun JsonObject.nutritionNumber(vararg keys: String): Double? {
        val scopes = listOf(this) + listOfNotNull(this["nutrition"] as? JsonObject)
        keys.forEach { key ->
            scopes.forEach { scope -> scope.number(key)?.let { return it } }
        }
        val items = itemObjects()
        if (items.size == 1) return items.first().nutritionNumber(*keys)
        keys.forEach { key ->
            val values = items.map { it.nutritionNumber(key) }
            if (values.isNotEmpty() && values.all { it != null }) return values.sumOf { it ?: 0.0 }
        }
        return null
    }
    private fun JsonObject.normalizeDate(): String? {
        val value = string("date")?.trim() ?: return null
        return when (value.lowercase()) {
            "today", "今天", "今日", "now", "当天" -> null
            else -> value
        }
    }

    private data class RawMeasure(val amount: Double, val unit: String?)

    private val measurePattern = Regex("""^\s*(\d+(?:\.\d+)?)\s*(ml|毫升|l|liter|litre|升)?\s*$""", RegexOption.IGNORE_CASE)

    private fun JsonObject.waterMeasure(): RawMeasure? {
        val keys = listOf(
            "ml", "amountMl", "amount_ml", "volumeMl", "volume_ml",
            "waterMl", "water_ml", "valueMl", "amount", "quantity", "value",
        )
        keys.forEach { key ->
            val primitive = this[key] as? JsonPrimitive ?: return@forEach
            primitive.doubleOrNull?.takeIf { it.isFinite() }?.let { return RawMeasure(it, null) }
            val text = primitive.takeIf { it.isString }?.content ?: return@forEach
            measurePattern.matchEntire(text)?.let { match ->
                val amount = match.groupValues[1].toDoubleOrNull() ?: return@let
                return RawMeasure(amount, match.groupValues[2].takeIf(String::isNotBlank))
            }
        }
        return null
    }

    private fun JsonObject.draftArray(): JsonArray? =
        when (val value = this["drafts"] ?: this["records"] ?: this["entries"] ?: this["draft"] ?: this["record"]) {
            is JsonArray -> value
            is JsonObject -> JsonArray(listOf(value))
            else -> null
        }

    private fun String.toResponseKindOrNull(): AiResponseKind? = when (trim().uppercase()) {
        "RECORD", "RECORD_DRAFT", "RECORDS", "LOG_DRAFTS" -> AiResponseKind.RECORD_DRAFTS
        "DISH", "DISH_ESTIMATE_DRAFT", "MEAL_ESTIMATE" -> AiResponseKind.DISH_ESTIMATE
        else -> enumValues<AiResponseKind>().firstOrNull { it.name == trim().uppercase() }
    }

    private val FORBIDDEN_INSIGHT_KEYS = setOf(
        "action",
        "actions",
        "destination",
        "destinations",
        "route",
        "routes",
        "url",
        "urls",
        "uri",
        "uris",
    )
    private val FORBIDDEN_COMPACT_INSIGHT_KEYS = setOf(
        "openscreen",
        "openreview",
        "opentrend",
        "openfoodpicker",
    )

    const val LOCAL_DATA_REQUIRED_KEY = "LOCAL_DATA_REQUIRED"
}
