package com.joont.loseweight.ui.ai

import java.time.LocalDateTime
import java.time.ZoneId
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

    @Test
    fun `发送历史只取可读文本而不回灌协议响应与内部存储信封`() {
        val storedInsight =
            """{"schemaVersion":2,"response":{"kind":"INSIGHT","text":"先按当前节奏观察。"},"evidence":[]}"""
        val rawAnswer = """{"kind":"ANSWER","text":"直接回答"}"""
        val entries = listOf(
            entry("u1", 1),
            entry("a2", 2, "先按当前节奏观察。").copy(rawContent = storedInsight),
            entry("u3", 3),
            entry("a4", 4, "直接回答").copy(rawContent = rawAnswer),
            entry("a5", 5, "这次回答格式不太完整").copy(rawContent = ""),
        )

        val history = aiRequestHistory(entries, limit = 10)

        assertEquals(
            listOf("u1", "先按当前节奏观察。", "u3", "直接回答", "这次回答格式不太完整"),
            history.map { it.content },
        )
        assertFalse(history.any { "schemaVersion" in it.content || "\"evidence\"" in it.content })
    }

    @Test
    fun `发送历史跳过仅承载动作卡的空正文消息`() {
        val entries = listOf(
            entry("u1", 1, "我喝了水"),
            entry("a2", 2, "好的。"),
            entry("a3", 3, ""),
            entry("a4", 4, "   "),
            entry("u5", 5, "谢谢"),
        )

        val history = aiRequestHistory(entries, limit = 10)

        assertEquals(listOf("我喝了水", "好的。", "谢谢"), history.map { it.content })
    }

    @Test
    fun `聊天时间今天只显示时分而更早消息显示昨天或日期`() {
        val zone = ZoneId.of("Asia/Shanghai")
        fun millis(year: Int, month: Int, day: Int, hour: Int, minute: Int) =
            LocalDateTime.of(year, month, day, hour, minute).atZone(zone).toInstant().toEpochMilli()
        val now = millis(2026, 12, 21, 12, 0)

        assertEquals("09:05", formatAiMessageTimestamp(millis(2026, 12, 21, 9, 5), now, zone))
        assertEquals("昨天 23:30", formatAiMessageTimestamp(millis(2026, 12, 20, 23, 30), now, zone))
        assertEquals("12月19日 08:00", formatAiMessageTimestamp(millis(2026, 12, 19, 8, 0), now, zone))
        assertEquals("2025年12月31日 08:00", formatAiMessageTimestamp(millis(2025, 12, 31, 8, 0), now, zone))
    }
}
