package com.joont.loseweight.domain.ai

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

data class AiStoredEnvelope(
    val schemaVersion: Int,
    val envelope: AiEnvelope,
    val evidence: List<AiEvidenceFact> = emptyList(),
    val foodCandidates: AiFoodCandidateBundle? = null,
)

sealed interface AiStoredDecodeResult {
    data class Success(val stored: AiStoredEnvelope) : AiStoredDecodeResult
    data class Failure(val reason: String) : AiStoredDecodeResult
}

object AiStoredEnvelopeCodec {
    private val json = Json { ignoreUnknownKeys = false }

    fun encode(
        envelope: AiEnvelope,
        evidence: List<AiEvidenceFact>,
        foodCandidates: AiFoodCandidateBundle? = null,
    ): String {
        require(envelope.kind == AiResponseKind.INSIGHT) { "只有洞察需要保存事实快照" }
        return buildJsonObject {
            put("schemaVersion", 2)
            put("response", encodeInsightEnvelope(envelope))
            putJsonArray("evidence") { evidence.forEach { add(encodeFact(it)) } }
            foodCandidates?.let { bundle ->
                put("foodCandidates", encodeCandidates(bundle))
                put("foodIdsByCandidateId", encodeCandidateFoodIds(bundle))
            }
        }.toString()
    }

    fun encodeWithCandidates(envelope: AiEnvelope, foodCandidates: AiFoodCandidateBundle): String {
        require(foodCandidates.publicCandidates.isNotEmpty()) { "缺少食物候选" }
        val response = when (envelope.kind) {
            AiResponseKind.ANSWER -> buildJsonObject {
                put("kind", AiResponseKind.ANSWER.name)
                put("text", envelope.text)
            }
            AiResponseKind.RECORD_DRAFTS ->
                json.parseToJsonElement(AiEnvelopeEncoder.encodeRecordDrafts(envelope)) as JsonObject
            AiResponseKind.DISH_ESTIMATE ->
                json.parseToJsonElement(AiEnvelopeEncoder.encodeDishEstimate(envelope)) as JsonObject
            AiResponseKind.PHOTO_NUTRITION ->
                json.parseToJsonElement(AiEnvelopeEncoder.encodePhoto(envelope)) as JsonObject
            else -> error("这种回复不支持附带食物候选")
        }
        return buildJsonObject {
            put("schemaVersion", 3)
            put("response", response)
            put("foodCandidates", encodeCandidates(foodCandidates))
            put("foodIdsByCandidateId", encodeCandidateFoodIds(foodCandidates))
        }.toString()
    }

    fun encodePhoto(envelope: AiEnvelope): String = buildJsonObject {
        put("schemaVersion", 4)
        put("response", json.parseToJsonElement(AiEnvelopeEncoder.encodePhoto(envelope)))
    }.toString()

    fun decode(raw: String): AiStoredDecodeResult {
        val root = runCatching { json.parseToJsonElement(raw) as? JsonObject }.getOrNull()
            ?: return AiStoredDecodeResult.Failure("消息 JSON 无效")
        val version = (root["schemaVersion"] as? JsonPrimitive)?.intOrNull
        if (version == null) {
            return when (val parsed = AiEnvelopeParser.parse(raw)) {
                is AiParseResult.Success -> AiStoredDecodeResult.Success(AiStoredEnvelope(1, parsed.envelope))
                is AiParseResult.Failure -> AiStoredDecodeResult.Failure(parsed.reason)
            }
        }
        val allowedKeys = setOf("schemaVersion", "response", "evidence", "foodCandidates", "foodIdsByCandidateId")
        if (version !in 2..4 || !root.keys.all { it in allowedKeys }) {
            return AiStoredDecodeResult.Failure("不支持的消息版本")
        }
        val response = root["response"] as? JsonObject
            ?: return AiStoredDecodeResult.Failure("缺少回复内容")
        val parsed = when (val result = AiEnvelopeParser.parse(response.toString())) {
            is AiParseResult.Success -> result.envelope
            is AiParseResult.Failure -> return AiStoredDecodeResult.Failure(result.reason)
        }
        if (version == 4) {
            if (parsed.kind != AiResponseKind.PHOTO_NUTRITION || parsed.photo == null) {
                return AiStoredDecodeResult.Failure("照片识别结果无效")
            }
            return AiStoredDecodeResult.Success(AiStoredEnvelope(4, parsed))
        }
        if (version == 3) {
            val candidates = decodeCandidates(root)?.takeIf { it.publicCandidates.isNotEmpty() }
                ?: return AiStoredDecodeResult.Failure("缺少食物候选")
            return AiStoredDecodeResult.Success(AiStoredEnvelope(3, parsed, emptyList(), candidates))
        }
        val evidenceArray = root["evidence"] as? JsonArray
            ?: return AiStoredDecodeResult.Failure("缺少事实快照")
        val evidence = evidenceArray.map { element ->
            decodeFact(element as? JsonObject) ?: return AiStoredDecodeResult.Failure("事实快照无效")
        }
        val candidates = decodeCandidates(root)
        return AiStoredDecodeResult.Success(AiStoredEnvelope(2, parsed, evidence, candidates))
    }

    private fun encodeInsightEnvelope(envelope: AiEnvelope): JsonObject = buildJsonObject {
        val insight = envelope.insight ?: error("缺少洞察")
        put("kind", AiResponseKind.INSIGHT.name)
        put("text", envelope.text)
        putJsonObject("insight") {
            put("task", insight.task.name)
            insight.nextStepFocus?.let { put("nextStepFocus", it.name) }
            put("primary", encodeSuggestion(insight.primary))
            put("alternatives", buildJsonArray { insight.alternatives.forEach { add(encodeSuggestion(it)) } })
        }
    }

    private fun encodeSuggestion(suggestion: AiInsightSuggestion): JsonObject = buildJsonObject {
        put("title", suggestion.title)
        put("bodyMarkdown", suggestion.bodyMarkdown)
        putJsonArray("evidenceIds") { suggestion.evidenceIds.forEach { add(JsonPrimitive(it)) } }
        suggestion.foodCandidateId?.let { put("foodCandidateId", it) }
    }

    private fun encodeFact(fact: AiEvidenceFact): JsonObject = buildJsonObject {
        put("id", fact.id)
        put("kind", fact.kind.name)
        fact.numberValue?.let { put("numberValue", it) }
        fact.flagValue?.let { put("flagValue", it) }
        if (fact.codes.isNotEmpty()) {
            putJsonArray("codes") { fact.codes.forEach { add(JsonPrimitive(it)) } }
        }
        put("observedEpochDay", fact.observedEpochDay)
    }

    private fun encodeCandidates(bundle: AiFoodCandidateBundle): JsonArray = buildJsonArray {
        bundle.publicCandidates.forEach { candidate ->
            add(buildJsonObject {
                put("candidateId", candidate.candidateId)
                put("name", candidate.name)
                put("portionLabel", candidate.portionLabel)
                put("grams", candidate.grams)
                put("kcal", candidate.kcal)
                put("proteinG", candidate.proteinG)
                put("fatG", candidate.fatG)
                put("carbsG", candidate.carbsG)
            })
        }
    }

    private fun encodeCandidateFoodIds(bundle: AiFoodCandidateBundle): JsonObject = buildJsonObject {
        bundle.foodIdsByCandidateId.forEach { (candidateId, foodId) -> put(candidateId, foodId) }
    }

    private fun decodeFact(item: JsonObject?): AiEvidenceFact? {
        item ?: return null
        if (!item.keys.all { it in setOf("id", "kind", "numberValue", "flagValue", "codes", "observedEpochDay") }) {
            return null
        }
        val id = item.string("id")?.takeIf(String::isNotBlank) ?: return null
        val kind = item.string("kind")?.let { raw -> AiEvidenceKind.entries.firstOrNull { it.name == raw } } ?: return null
        val number = (item["numberValue"] as? JsonPrimitive)?.doubleOrNull
        val flag = (item["flagValue"] as? JsonPrimitive)?.takeIf { !it.isString }?.content?.toBooleanStrictOrNull()
        val codes = (item["codes"] as? JsonArray).orEmpty().mapNotNull {
            (it as? JsonPrimitive)?.takeIf(JsonPrimitive::isString)?.content
        }
        val day = (item["observedEpochDay"] as? JsonPrimitive)?.intOrNull ?: return null
        return AiEvidenceFact(id, kind, number, flag, codes, day.toLong())
    }

    private fun decodeCandidates(root: JsonObject): AiFoodCandidateBundle? {
        val array = root["foodCandidates"] as? JsonArray ?: return null
        val candidates = array.map { element ->
            val item = element as? JsonObject ?: return null
            AiFoodCandidate(
                candidateId = item.string("candidateId") ?: return null,
                name = item.string("name") ?: return null,
                portionLabel = item.string("portionLabel") ?: return null,
                grams = (item["grams"] as? JsonPrimitive)?.doubleOrNull ?: return null,
                kcal = (item["kcal"] as? JsonPrimitive)?.intOrNull ?: return null,
                proteinG = (item["proteinG"] as? JsonPrimitive)?.doubleOrNull ?: return null,
                fatG = (item["fatG"] as? JsonPrimitive)?.doubleOrNull ?: return null,
                carbsG = (item["carbsG"] as? JsonPrimitive)?.doubleOrNull ?: return null,
            )
        }
        val idsObject = root["foodIdsByCandidateId"] as? JsonObject ?: return null
        val ids = idsObject.mapNotNull { (key, value) ->
            (value as? JsonPrimitive)?.takeIf(JsonPrimitive::isString)?.content?.let { key to it }
        }.toMap()
        return AiFoodCandidateBundle(candidates, ids)
    }

    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)?.takeIf(JsonPrimitive::isString)?.content
}
