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
    fun `纯文本回复按原样流式输出`() {
        val extractor = AiStreamingTextExtractor()
        assertEquals("今天", extractor.accept("今天"))
        assertEquals("不错", extractor.accept("不错"))
        assertEquals("今天不错", extractor.visibleText)
    }

    @Test
    fun `协议兼容 content 字段并增量去掉 JSON 外壳`() {
        val extractor = AiStreamingTextExtractor()
        assertEquals("", extractor.accept("{\"kind\":\"ANSWER\","))
        assertEquals("你好", extractor.accept("\"content\":\"你好"))
        assertEquals("，今天也要好好吃饭", extractor.accept("，今天也要好好吃饭\"}"))
    }
}
