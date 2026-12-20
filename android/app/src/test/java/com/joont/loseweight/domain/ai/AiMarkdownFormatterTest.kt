package com.joont.loseweight.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiMarkdownFormatterTest {
    @Test
    fun `基础 Markdown 转为富文本并移除可见标记`() {
        val formatted = AiMarkdownFormatter.format("**烧烤**和*清蒸*，`少油`。")

        assertEquals("烧烤和清蒸，少油。", formatted.text)
        assertTrue(formatted.spans.any { it.start == 0 && it.end == 2 && AiMarkdownStyle.BOLD in it.styles })
        assertTrue(formatted.spans.any { it.start == 3 && it.end == 5 && AiMarkdownStyle.ITALIC in it.styles })
        assertTrue(formatted.spans.any { it.start == 6 && it.end == 8 && AiMarkdownStyle.CODE in it.styles })
    }

    @Test
    fun `标题列表链接和代码围栏不显示语法字符`() {
        val raw = """
            ## 今日建议
            - 吃 **蔬菜**
            - 看 [详细说明](https://example.com)
            ```
            少油
            ```
        """.trimIndent()

        val formatted = AiMarkdownFormatter.format(raw)

        assertEquals("今日建议\n• 吃 蔬菜\n• 看 详细说明\n\n少油", formatted.text)
    }

    @Test
    fun `流式未闭合标记与普通下划线字段安全处理`() {
        assertEquals("还没结束", AiMarkdownFormatter.format("**还没结束").text)
        assertEquals("model_name 和 重点", AiMarkdownFormatter.format("model_name 和 _重点_").text)
    }
}
