package com.joont.loseweight.domain.ai

sealed interface AiStreamEvent {
    data class Delta(val text: String) : AiStreamEvent
    data class Completed(val content: String, val model: String) : AiStreamEvent
    data class Failure(val kind: AiProvider.ErrorKind) : AiStreamEvent
}

/**
 * 把协议 JSON 中面向用户的 text/clarification 字段增量提取出来，
 * 同时兼容服务商直接返回纯文本，避免流式过程中展示 JSON 外壳。
 */
class AiStreamingTextExtractor {
    private val raw = StringBuilder()
    private var visible = ""

    val visibleText: String get() = visible

    fun accept(chunk: String): String {
        if (chunk.isEmpty()) return ""
        raw.append(chunk)
        val next = extractVisible(raw.toString())
        val delta = when {
            next.startsWith(visible) -> next.removePrefix(visible)
            else -> next
        }
        visible = next
        return delta
    }

    private fun extractVisible(rawText: String): String {
        val firstContent = rawText.indexOfFirst { !it.isWhitespace() }
        if (firstContent < 0) return ""
        if (rawText[firstContent] != '{') return rawText.substring(firstContent)
        return decodeField(rawText, "text")?.takeIf(String::isNotBlank)
            ?: decodeField(rawText, "content")?.takeIf(String::isNotBlank)
            ?: decodeField(rawText, "clarification")
            ?: ""
    }

    private fun decodeField(rawText: String, field: String): String? {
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
