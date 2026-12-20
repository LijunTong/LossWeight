package com.joont.loseweight.domain.ai

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

object AiSafeDisplayText {
    const val INVALID_FORMAT_MESSAGE =
        "AI 这次返回的内容格式不完整，我没有执行任何记录。请重试，或继续手动记录。"

    private val json = Json { ignoreUnknownKeys = true }
    private val fencedJson = Regex("""```(?:json)?\s*(.*?)```""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val humanKeys = listOf("text", "content", "answer", "reply", "message", "clarification")

    fun fromRaw(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return INVALID_FORMAT_MESSAGE
        val jsonPayload = jsonPayload(trimmed)
        if (jsonPayload == null) {
            return if (looksJsonLike(trimmed)) INVALID_FORMAT_MESSAGE else trimmed
        }
        val root = runCatching { json.parseToJsonElement(jsonPayload) }.getOrNull()
            ?: return INVALID_FORMAT_MESSAGE
        val text = extractHumanText(root)?.trim().orEmpty()
        return text.takeIf { it.isNotBlank() && !looksJsonLike(it) } ?: INVALID_FORMAT_MESSAGE
    }

    private fun jsonPayload(text: String): String? {
        if (text.startsWith("{") || text.startsWith("[")) return text
        fencedJson.find(text)?.groupValues?.getOrNull(1)?.trim()?.let { fenced ->
            if (fenced.startsWith("{") || fenced.startsWith("[")) return fenced
        }
        if (!looksJsonLike(text)) return null
        val firstObject = text.indexOf('{')
        val firstArray = text.indexOf('[')
        val start = listOf(firstObject, firstArray).filter { it >= 0 }.minOrNull() ?: return null
        return text.substring(start)
    }

    private fun extractHumanText(element: JsonElement): String? = when (element) {
        is JsonObject -> {
            humanKeys.firstNotNullOfOrNull { key ->
                (element[key] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf(String::isNotBlank)
            } ?: element.values.filter { it is JsonObject || it is JsonArray }.firstNotNullOfOrNull(::extractHumanText)
        }
        is JsonArray -> element.firstNotNullOfOrNull(::extractHumanText)
        is JsonPrimitive -> null
    }

    private fun looksJsonLike(text: String): Boolean {
        val trimmed = text.trimStart()
        return trimmed.startsWith("{") ||
            trimmed.startsWith("[") ||
            trimmed.startsWith("```") ||
            "\"kind\"" in trimmed ||
            "\"drafts\"" in trimmed ||
            "\"text\"" in trimmed
    }
}
