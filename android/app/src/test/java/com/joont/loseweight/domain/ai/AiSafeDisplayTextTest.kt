package com.joont.loseweight.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class AiSafeDisplayTextTest {
    @Test
    fun `无效 envelope 只提取可读 text 不返回整个 JSON`() {
        val raw = """{"kind":"RECORD_DRAFTS","text":"这条记录缺少必要字段，请重新告诉我。","drafts":[{"type":"FOOD"}]}"""
        val display = AiSafeDisplayText.fromRaw(raw)
        assertEquals("这条记录缺少必要字段，请重新告诉我。", display)
        assertFalse(display.contains("\"kind\""))
    }

    @Test
    fun `没有可读字段的 JSON 或数组统一显示友好提示`() {
        assertEquals(AiSafeDisplayText.INVALID_FORMAT_MESSAGE, AiSafeDisplayText.fromRaw("""{"error":{"code":500}}"""))
        assertEquals(AiSafeDisplayText.INVALID_FORMAT_MESSAGE, AiSafeDisplayText.fromRaw("""[{"foo":"bar"}]"""))
    }

    @Test
    fun `非 JSON 纯文本仍按原文显示`() {
        assertEquals("今天就按这个节奏继续。", AiSafeDisplayText.fromRaw("今天就按这个节奏继续。"))
    }
}
