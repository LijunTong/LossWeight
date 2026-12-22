package com.joont.loseweight.domain.ai

sealed interface AiStreamEvent {
    data class Delta(val text: String) : AiStreamEvent
    data class Completed(val content: String, val model: String) : AiStreamEvent
    data class Failure(val kind: AiProvider.ErrorKind) : AiStreamEvent
}

/**
 * 自由正文增量展示；旧版整段 JSON 回复仍只显示其中的用户文本。
 * 动作围栏由 AiReplyParser 在流式中隐藏，不把 JSON 外壳展示给用户。
 */
class AiStreamingTextExtractor {
    private val raw = StringBuilder()
    private var visible = ""

    val visibleText: String get() = visible

    fun accept(chunk: String): String {
        if (chunk.isEmpty()) return ""
        raw.append(chunk)
        val next = extractVisible(raw.toString())
        if (visible.startsWith(next)) return ""
        val delta = if (next.startsWith(visible)) next.removePrefix(visible) else next
        visible = next
        return delta
    }

    private fun extractVisible(rawText: String): String {
        val trimmed = rawText.trimStart()
        if (trimmed.isEmpty()) return ""
        if (looksLikeLegacyJson(trimmed)) return legacyJsonVisible(rawText)
        return AiReplyParser.streamingVisible(rawText)
    }

    private fun looksLikeLegacyJson(trimmed: String): Boolean {
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) return true
        if (!trimmed.startsWith("```")) return false
        val afterOpening = trimmed.removePrefix("```")
        if (!afterOpening.contains('\n')) return false
        val info = afterOpening.substringBefore('\n').trim().lowercase()
        if (info.isNotEmpty() && info != "json") return false
        val body = afterOpening.substringAfter('\n').trimStart()
        return body.startsWith("{") || body.startsWith("[")
    }

    companion object {
        internal fun legacyJsonVisible(rawText: String): String {
            val trimmed = rawText.trimStart()
            val payload = when {
                trimmed.startsWith("{") || trimmed.startsWith("[") -> trimmed
                trimmed.startsWith("```") -> trimmed.substringAfter('\n', "").substringBefore("```").trimStart()
                else -> return ""
            }
            if (!payload.startsWith("{") && !payload.startsWith("[")) return ""
            val extracted = decodeLegacyField(rawText, "text")?.takeIf(String::isNotBlank)
                ?: decodeLegacyField(rawText, "content")?.takeIf(String::isNotBlank)
                ?: decodeLegacyField(rawText, "clarification")
                ?: ""
            val trimmedText = extracted.trimStart()
            return if (
                trimmedText.startsWith("{") ||
                trimmedText.startsWith("[") ||
                trimmedText.startsWith("```")
            ) {
                ""
            } else {
                extracted
            }
        }

        private fun decodeLegacyField(rawText: String, field: String): String? {
            val match = Regex("\"$field\"\\s*:\\s*\"").find(rawText) ?: return null
            val out = StringBuilder()
            var index = match.range.last + 1
            while (index < rawText.length) {
                when (val char = rawText[index]) {
                    '"' -> return out.toString()
                    '\\' -> {
                        if (index + 1 >= rawText.length) return out.toString()
                        when (val escaped = rawText[index + 1]) {
                            '"', '\\', '/' -> out.append(escaped)
                            'b' -> out.append('\b')
                            'f' -> out.append('\u000C')
                            'n' -> out.append('\n')
                            'r' -> out.append('\r')
                            't' -> out.append('\t')
                            'u' -> {
                                if (index + 5 >= rawText.length) return out.toString()
                                val code = rawText.substring(index + 2, index + 6).toIntOrNull(16)
                                    ?: return out.toString()
                                out.append(code.toChar())
                                index += 6
                                continue
                            }
                            else -> out.append(escaped)
                        }
                        index += 2
                    }
                    else -> {
                        out.append(char)
                        index++
                    }
                }
            }
            return out.toString()
        }
    }
}
