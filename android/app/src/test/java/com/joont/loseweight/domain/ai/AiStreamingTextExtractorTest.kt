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
    fun `非协议纯文本不直接流式展示等待最终安全处理`() {
        val extractor = AiStreamingTextExtractor()
        assertEquals("", extractor.accept("今天"))
        assertEquals("", extractor.accept("不错"))
        assertEquals("", extractor.visibleText)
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
