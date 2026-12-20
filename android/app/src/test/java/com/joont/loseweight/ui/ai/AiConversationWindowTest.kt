package com.joont.loseweight.ui.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class AiConversationWindowTest {
    private fun entry(id: String, at: Long, text: String = id) = AiChatEntry(
        id = id,
        role = if (id.startsWith("u")) "user" else "assistant",
        text = text,
        createdAtMillis = at,
    )

    @Test
    fun `最近一页更新时保留已经加载的更早记录`() {
        val current = listOf(entry("m1", 1), entry("m2", 2), entry("m3", 3))
        val recent = listOf(entry("m2", 2, "m2-new"), entry("m3", 3), entry("m4", 4))

        val merged = mergeRecentConversationPage(current, recent)

        assertEquals(listOf("m1", "m2", "m3", "m4"), merged.map { it.id })
        assertEquals("m2-new", merged[1].text)
    }

    @Test
    fun `加载更早一页时去重并按时间排序`() {
        val current = listOf(entry("m3", 3), entry("m4", 4))
        val older = listOf(entry("m1", 1), entry("m2", 2), entry("m3", 3, "duplicate"))

        val merged = mergeEarlierConversationPage(current, older)

        assertEquals(listOf("m1", "m2", "m3", "m4"), merged.map { it.id })
        assertEquals("duplicate", merged[2].text)
    }

    @Test
    fun `重试请求历史排除失败的用户消息且仍只取最近六条`() {
        val entries = (1..8).map { index ->
            entry(if (index % 2 == 0) "u$index" else "a$index", index.toLong())
        }

        val history = aiRequestHistory(entries, excludedIds = setOf("u8"))

        assertEquals(6, history.size)
        assertFalse(history.any { it.content == "u8" })
        assertEquals("u2", history.first().content)
        assertEquals("a7", history.last().content)
    }
}
