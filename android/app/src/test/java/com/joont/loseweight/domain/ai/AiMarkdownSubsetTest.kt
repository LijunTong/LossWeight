package com.joont.loseweight.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiMarkdownSubsetTest {
    @Test
    fun `解析普通段落粗体与无序列表`() {
        val result = AiMarkdownSubset.parse("先观察 **近期趋势**。\n\n- 按原节奏记录\n- 之后再看变化")
        val success = result as AiMarkdownParseResult.Success
        assertEquals(2, success.blocks.size)
        val paragraph = success.blocks[0] as AiMarkdownBlock.Paragraph
        assertEquals("先观察 近期趋势。", paragraph.text.text)
        assertTrue(paragraph.text.spans.any { AiMarkdownStyle.BOLD in it.styles })
        val bullets = success.blocks[1] as AiMarkdownBlock.Bullets
        assertEquals(listOf("按原节奏记录", "之后再看变化"), bullets.items.map { it.text })
    }

    @Test
    fun `拒绝标题表格代码图片链接HTML与引用块`() {
        listOf(
            "# 标题",
            "| a | b |",
            "```\ncode\n```",
            "`code`",
            "![图](https://example.com/a.png)",
            "[说明](https://example.com)",
            "https://example.com",
            "<b>重点</b>",
            "> 引用",
        ).forEach { raw ->
            assertTrue(raw, AiMarkdownSubset.parse(raw) is AiMarkdownParseResult.Failure)
        }
    }

    @Test
    fun `拒绝嵌套列表和超过数量上限`() {
        assertTrue(AiMarkdownSubset.parse("- 外层\n  - 内层") is AiMarkdownParseResult.Failure)
        assertTrue(AiMarkdownSubset.parse("段一\n\n段二\n\n段三") is AiMarkdownParseResult.Failure)
        assertTrue(
            AiMarkdownSubset.parse("- 一\n- 二\n- 三\n- 四\n- 五") is AiMarkdownParseResult.Failure,
        )
    }

    @Test
    fun `拒绝不支持的强调语法和超长段落列表`() {
        listOf("**未闭合", "这是 *斜体*", "这是 _斜体_", "这是 `代码`").forEach {
            assertTrue(it, AiMarkdownSubset.parse(it) is AiMarkdownParseResult.Failure)
        }
        assertTrue(AiMarkdownSubset.parse("字".repeat(121)) is AiMarkdownParseResult.Failure)
        assertTrue(AiMarkdownSubset.parse("- " + "字".repeat(49)) is AiMarkdownParseResult.Failure)
    }
}
