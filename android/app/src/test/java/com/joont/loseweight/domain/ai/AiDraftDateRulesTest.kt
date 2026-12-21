package com.joont.loseweight.domain.ai

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AiDraftDateRulesTest {
    private val today = LocalDate.of(2026, 12, 21)

    @Test
    fun `中文与英文相对日期按今天解析`() {
        assertEquals(today, AiDraftDateRules.parse(null, today))
        assertEquals(today, AiDraftDateRules.parse("今天", today))
        assertEquals(today.minusDays(1), AiDraftDateRules.parse("昨天", today))
        assertEquals(today.minusDays(1), AiDraftDateRules.parse("yesterday", today))
        assertEquals(today.minusDays(2), AiDraftDateRules.parse("前天", today))
    }

    @Test
    fun `常见绝对日期格式和月日格式可解析`() {
        assertEquals(LocalDate.of(2026, 12, 20), AiDraftDateRules.parse("2026-12-20", today))
        assertEquals(LocalDate.of(2026, 12, 19), AiDraftDateRules.parse("2026/12/19", today))
        assertEquals(LocalDate.of(2026, 12, 20), AiDraftDateRules.parse("2026年12月20日", today))
        assertEquals(today, AiDraftDateRules.parse("2026年12月21日", today))
        assertEquals(LocalDate.of(2026, 12, 19), AiDraftDateRules.parse("12月19日", today))
        assertEquals(LocalDate.of(2026, 12, 19), AiDraftDateRules.parse("2026-12-19T08:30:00", today))
        assertNull(AiDraftDateRules.parse("某一天", today))
    }

    @Test
    fun `只接受今天到前天范围内的日期`() {
        assertEquals(today, AiDraftDateRules.parse("2026-12-21", today))
        assertEquals(LocalDate.of(2026, 12, 20), AiDraftDateRules.parse("2026/12/20", today))
        assertEquals(LocalDate.of(2026, 12, 19), AiDraftDateRules.parse("2026.12.19", today))
        assertNull(AiDraftDateRules.parse("2026-12-18", today))
        assertNull(AiDraftDateRules.parse("2025-12-31", today))
        assertNull(AiDraftDateRules.parse("2026-12-22", today))
        assertNull(AiDraftDateRules.parse("2026-12-23T08:30:00", today))
    }

    @Test
    fun `跨年时月日格式可解析为昨天或前天`() {
        val newYear = LocalDate.of(2026, 1, 1)
        assertEquals(LocalDate.of(2025, 12, 31), AiDraftDateRules.parse("12月31日", newYear))
        assertEquals(LocalDate.of(2025, 12, 30), AiDraftDateRules.parse("12/30", newYear))
        assertNull(AiDraftDateRules.parse("12/29", newYear))
    }

    @Test
    fun `可选日期仅包含今天昨天和前天`() {
        assertEquals(
            listOf(today, today.minusDays(1), today.minusDays(2)),
            AiDraftDateRules.allowedDates(today),
        )
        assertEquals("今天", AiDraftDateRules.label(today, today))
        assertEquals("昨天", AiDraftDateRules.label(today.minusDays(1), today))
        assertEquals("前天", AiDraftDateRules.label(today.minusDays(2), today))
    }
}
