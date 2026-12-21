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
        assertEquals(LocalDate.of(2026, 12, 18), AiDraftDateRules.parse("2026年12月18日", today))
        assertEquals(LocalDate.of(2026, 12, 17), AiDraftDateRules.parse("12月17日", today))
        assertEquals(LocalDate.of(2025, 12, 31), AiDraftDateRules.parse("2025-12-31", today))
        assertNull(AiDraftDateRules.parse("某一天", today))
    }
}
