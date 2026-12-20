package com.joont.loseweight.domain.ai

enum class AiMarkdownStyle {
    BOLD,
    ITALIC,
    CODE,
}

data class AiMarkdownSpan(
    val start: Int,
    val end: Int,
    val styles: Set<AiMarkdownStyle>,
)

data class AiMarkdownText(
    val text: String,
    val spans: List<AiMarkdownSpan>,
)

object AiMarkdownFormatter {
    private val fenceLine = Regex("""(?m)^\s*```[^\n]*$""")
    private val heading = Regex("""^\s{0,3}#{1,6}\s+""")
    private val bullet = Regex("""^(\s*)[-*+]\s+""")
    private val link = Regex("""!?\[([^]]+)]\([^)]+\)""")

    fun format(raw: String): AiMarkdownText {
        var normalized = raw.replace("\r\n", "\n").replace('\r', '\n').trim()
        normalized = fenceLine.replace(normalized, "").trim()
        normalized = link.replace(normalized) { match -> match.groupValues[1] }
        normalized = normalized.lines().joinToString("\n") { line ->
            bullet.replace(heading.replace(line, "")) { match -> match.groupValues[1] + "• " }
        }.trim()
        val out = StringBuilder()
        val spans = mutableListOf<AiMarkdownSpan>()
        appendMarkdown(normalized, emptySet(), out, spans)
        return AiMarkdownText(out.toString(), coalesceSpans(spans))
    }

    private fun appendMarkdown(
        input: String,
        styles: Set<AiMarkdownStyle>,
        out: StringBuilder,
        spans: MutableList<AiMarkdownSpan>,
    ) {
        var index = 0
        while (index < input.length) {
            if (input[index] == '\\' && index + 1 < input.length && input[index + 1] in "\\`*_[]()") {
                appendPlain(input[index + 1].toString(), styles, out, spans)
                index += 2
                continue
            }
            when {
                input.startsWith("**", index) -> {
                    index = appendDelimited(input, index, "**", AiMarkdownStyle.BOLD, styles, out, spans, parseNested = true)
                }
                input.startsWith("__", index) -> {
                    index = appendDelimited(input, index, "__", AiMarkdownStyle.BOLD, styles, out, spans, parseNested = true)
                }
                input[index] == '`' -> {
                    index = appendDelimited(input, index, "`", AiMarkdownStyle.CODE, styles, out, spans, parseNested = false)
                }
                input[index] == '*' -> {
                    index = appendDelimited(input, index, "*", AiMarkdownStyle.ITALIC, styles, out, spans, parseNested = true)
                }
                input[index] == '_' && canStartUnderscoreEmphasis(input, index) -> {
                    index = appendDelimited(input, index, "_", AiMarkdownStyle.ITALIC, styles, out, spans, parseNested = true)
                }
                else -> {
                    appendPlain(input[index].toString(), styles, out, spans)
                    index++
                }
            }
        }
    }

    private fun appendDelimited(
        input: String,
        start: Int,
        marker: String,
        style: AiMarkdownStyle,
        styles: Set<AiMarkdownStyle>,
        out: StringBuilder,
        spans: MutableList<AiMarkdownSpan>,
        parseNested: Boolean,
    ): Int {
        val contentStart = start + marker.length
        val close = input.indexOf(marker, contentStart)
        val nextStyles = styles + style
        if (close < 0) {
            val rest = input.substring(contentStart)
            if (parseNested) appendMarkdown(rest, nextStyles, out, spans)
            else appendPlain(rest, nextStyles, out, spans)
            return input.length
        }
        val content = input.substring(contentStart, close)
        if (parseNested) appendMarkdown(content, nextStyles, out, spans)
        else appendPlain(content, nextStyles, out, spans)
        return close + marker.length
    }

    private fun appendPlain(
        text: String,
        styles: Set<AiMarkdownStyle>,
        out: StringBuilder,
        spans: MutableList<AiMarkdownSpan>,
    ) {
        if (text.isEmpty()) return
        val start = out.length
        out.append(text)
        if (styles.isNotEmpty()) spans += AiMarkdownSpan(start, out.length, styles)
    }

    private fun canStartUnderscoreEmphasis(input: String, index: Int): Boolean {
        if (index + 1 >= input.length || input[index + 1].isWhitespace()) return false
        if (index == 0) return true
        val previous = input[index - 1]
        return previous.isWhitespace() || previous in "（）()[]{}，,。.;；:：!?！？"
    }

    private fun coalesceSpans(spans: List<AiMarkdownSpan>): List<AiMarkdownSpan> {
        val merged = mutableListOf<AiMarkdownSpan>()
        spans.forEach { span ->
            val last = merged.lastOrNull()
            if (last != null && last.end == span.start && last.styles == span.styles) {
                merged[merged.lastIndex] = last.copy(end = span.end)
            } else {
                merged += span
            }
        }
        return merged
    }
}
