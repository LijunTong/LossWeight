package com.joont.loseweight.domain.ai

sealed interface AiMarkdownBlock {
    data class Paragraph(val text: AiMarkdownText) : AiMarkdownBlock
    data class Bullets(val items: List<AiMarkdownText>) : AiMarkdownBlock
}

sealed interface AiMarkdownParseResult {
    data class Success(val blocks: List<AiMarkdownBlock>) : AiMarkdownParseResult
    data class Failure(val reason: String) : AiMarkdownParseResult
}

object AiMarkdownSubset {
    private val heading = Regex("""^\s{0,3}#{1,6}\s""")
    private val blockQuote = Regex("""^\s*>""")
    private val html = Regex("""<[^>]+>""")
    private val link = Regex("""!?\[[^]]*]\([^)]+\)""")
    private val url = Regex("""https?://""", RegexOption.IGNORE_CASE)

    fun parse(raw: String): AiMarkdownParseResult {
        val normalized = raw.replace("\r\n", "\n").replace('\r', '\n').trim()
        if (normalized.isBlank()) return AiMarkdownParseResult.Failure("正文为空")
        if (normalized.lines().any { it.contains("```") } || normalized.contains('`')) {
            return AiMarkdownParseResult.Failure("不支持代码")
        }
        if (normalized.lines().any { heading.containsMatchIn(it) || blockQuote.containsMatchIn(it) || it.contains('|') }) {
            return AiMarkdownParseResult.Failure("不支持标题、引用或表格")
        }
        if (html.containsMatchIn(normalized) || link.containsMatchIn(normalized) || url.containsMatchIn(normalized)) {
            return AiMarkdownParseResult.Failure("不支持 HTML 或链接")
        }

        val blocks = mutableListOf<AiMarkdownBlock>()
        val paragraphLines = mutableListOf<String>()
        val bulletLines = mutableListOf<String>()

        fun parseInline(text: String): AiMarkdownText? {
            if ((text.split("**").size - 1) % 2 != 0) return null
            val withoutBold = text.replace("**", "")
            if ('*' in withoutBold || '_' in withoutBold) return null
            val formatted = AiMarkdownFormatter.format(text)
            if (formatted.spans.any { span -> span.styles.any { it != AiMarkdownStyle.BOLD } }) return null
            return formatted
        }

        fun flushParagraph(): Boolean {
            if (paragraphLines.isEmpty()) return true
            val rawParagraph = paragraphLines.joinToString("\n").trim()
            paragraphLines.clear()
            val formatted = parseInline(rawParagraph) ?: return false
            if (formatted.text.length > 120) return false
            blocks += AiMarkdownBlock.Paragraph(formatted)
            return true
        }

        fun flushBullets(): Boolean {
            if (bulletLines.isEmpty()) return true
            val items = bulletLines.map { line ->
                val formatted = parseInline(line) ?: return false
                if (formatted.text.length > 48) return false
                formatted
            }
            bulletLines.clear()
            blocks += AiMarkdownBlock.Bullets(items)
            return true
        }

        for (line in normalized.lines()) {
            when {
                line.isBlank() -> {
                    if (!flushParagraph() || !flushBullets()) return AiMarkdownParseResult.Failure("段落或列表格式无效")
                }
                line.startsWith("- ") -> {
                    if (!flushParagraph()) return AiMarkdownParseResult.Failure("段落格式无效")
                    bulletLines += line.removePrefix("- ").trim()
                }
                line.matches(Regex("""^\s+[-*+]\s.*""")) || line.startsWith("* ") || line.startsWith("+ ") -> {
                    return AiMarkdownParseResult.Failure("不支持嵌套或非短横线列表")
                }
                else -> {
                    if (!flushBullets()) return AiMarkdownParseResult.Failure("列表格式无效")
                    paragraphLines += line.trim()
                }
            }
        }
        if (!flushParagraph() || !flushBullets()) return AiMarkdownParseResult.Failure("段落或列表格式无效")
        val paragraphCount = blocks.count { it is AiMarkdownBlock.Paragraph }
        val bulletCount = blocks.filterIsInstance<AiMarkdownBlock.Bullets>().sumOf { it.items.size }
        if (paragraphCount > 2 || bulletCount > 4) {
            return AiMarkdownParseResult.Failure("段落或列表数量过多")
        }
        return AiMarkdownParseResult.Success(blocks)
    }
}
