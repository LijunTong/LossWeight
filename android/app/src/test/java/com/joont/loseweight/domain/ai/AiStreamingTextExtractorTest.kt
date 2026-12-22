package com.joont.loseweight.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Test

class AiStreamingTextExtractorTest {
    @Test
    fun `协议 JSON 只增量显示用户文本并正确还原转义`() {
        val extractor = AiStreamingTextExtractor()
        val output = buildString {
            listOf(
                """{"kind":"ANSWER","text":"你""",
                "好\\",
                "n今天也",
                """${'\\'}u597d吃饭"}""",
            ).forEach { append(extractor.accept(it)) }
        }
        assertEquals("你好\n今天也好吃饭", output)
        assertEquals(output, extractor.visibleText)
    }

    @Test
    fun `自由文本直接增量展示`() {
        val extractor = AiStreamingTextExtractor()
        assertEquals("今天", extractor.accept("今天"))
        assertEquals("不错", extractor.accept("不错"))
        assertEquals("今天不错", extractor.visibleText)
    }

    @Test
    fun `分片的动作围栏和内容在流式中始终不可见`() {
        val extractor = AiStreamingTextExtractor()
        val output = buildString {
            listOf(
                "先吃好早餐。\n```die",
                "t-actions\n[{\"type\":\"WATER\",\"ml\":250}]",
                "\n```\n记得喝水。",
            ).forEach { append(extractor.accept(it)) }
        }

        assertEquals("先吃好早餐。\n记得喝水。", output)
        assertEquals(output, extractor.visibleText)
    }

    @Test
    fun `正文换行后单独到达的动作围栏不会让已显示正文重复`() {
        val extractor = AiStreamingTextExtractor()
        val output = buildString {
            listOf(
                "先吃好早餐。\n",
                "```diet-actions\n",
                "[{\"type\":\"WATER\",\"ml\":250}]\n",
                "```\n",
                "记得喝水。",
            ).forEach { append(extractor.accept(it)) }
        }

        assertEquals("先吃好早餐。\n记得喝水。", output)
        assertEquals(output, extractor.visibleText)
    }

    @Test
    fun `普通代码块在闭合后显示且不被误删`() {
        val extractor = AiStreamingTextExtractor()
        val output = buildString {
            listOf(
                "例如：\n```json\n{\"foo\":",
                "\"bar\"}\n```\n",
            ).forEach { append(extractor.accept(it)) }
        }

        assertEquals("例如：\n```json\n{\"foo\":\"bar\"}\n```\n", output)
    }

    @Test
    fun `数组和围栏 JSON 都只显示可读文本不泄露外壳`() {
        val arrayExtractor = AiStreamingTextExtractor()
        assertEquals("", arrayExtractor.accept("[{\"kind\":\"ANSWER\","))
        assertEquals("可读回答", arrayExtractor.accept("\"text\":\"可读回答\"}"))

        val fencedExtractor = AiStreamingTextExtractor()
        assertEquals("", fencedExtractor.accept("```json\n{\"kind\":\"ANSWER\","))
        assertEquals("围栏文本", fencedExtractor.accept("\"text\":\"围栏文本\"}\n```"))
    }

    @Test
    fun `text 字段内部如果仍是 JSON 也不流式泄露`() {
        val extractor = AiStreamingTextExtractor()
        assertEquals("", extractor.accept("{\"kind\":\"ANSWER\",\"text\":\"{\\\"foo\\\":1}\"}"))
        assertEquals("", extractor.visibleText)
    }

    @Test
    fun `协议兼容 content 字段并增量去掉 JSON 外壳`() {
        val extractor = AiStreamingTextExtractor()
        assertEquals("", extractor.accept("{\"kind\":\"ANSWER\","))
        assertEquals("你好", extractor.accept("\"content\":\"你好"))
        assertEquals("，今天也要好好吃饭", extractor.accept("，今天也要好好吃饭\"}"))
    }
}
