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
)

sealed interface AiStoredDecodeResult {
    data class Success(val stored: AiStoredEnvelope) : AiStoredDecodeResult
    data class Failure(val reason: String) : AiStoredDecodeResult
}

object AiStoredEnvelopeCodec {
    private val json = Json { ignoreUnknownKeys = false }

    fun encode(envelope: AiEnvelope, evidence: List<AiEvidenceFact>): String {
        require(envelope.kind == AiResponseKind.INSIGHT) { "只有洞察需要保存事实快照" }
        return buildJsonObject {
            put("schemaVersion", 2)
            put("response", encodeInsightEnvelope(envelope))
            putJsonArray("evidence") { evidence.forEach { add(encodeFact(it)) } }
        }.toString()
    }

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
        if (version != 2 || root.keys != setOf("schemaVersion", "response", "evidence")) {
            return AiStoredDecodeResult.Failure("不支持的消息版本")
        }
        val response = root["response"] as? JsonObject
            ?: return AiStoredDecodeResult.Failure("缺少洞察响应")
        val parsed = when (val result = AiEnvelopeParser.parse(response.toString())) {
            is AiParseResult.Success -> result.envelope
            is AiParseResult.Failure -> return AiStoredDecodeResult.Failure(result.reason)
        }
        val evidenceArray = root["evidence"] as? JsonArray
            ?: return AiStoredDecodeResult.Failure("缺少事实快照")
        val evidence = evidenceArray.map { element ->
            decodeFact(element as? JsonObject) ?: return AiStoredDecodeResult.Failure("事实快照无效")
        }
        return AiStoredDecodeResult.Success(AiStoredEnvelope(2, parsed, evidence))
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

    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)?.takeIf(JsonPrimitive::isString)?.content
}
