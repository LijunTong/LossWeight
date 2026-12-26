package com.joont.loseweight.domain.rules

import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecordTimeRulesTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val today = LocalDate.of(2026, 12, 26)

    @Test
    fun `clock text parses common 24 hour forms and rejects invalid values`() {
        assertEquals(8 * 60 + 30, RecordTimeRules.parseClock("08:30"))
        assertEquals(8 * 60 + 30, RecordTimeRules.parseClock("8：30"))
        assertEquals(0, RecordTimeRules.parseClock("00:00"))
        assertEquals(23 * 60 + 59, RecordTimeRules.parseClock("23:59"))
        assertNull(RecordTimeRules.parseClock("24:00"))
        assertNull(RecordTimeRules.parseClock("08:60"))
        assertNull(RecordTimeRules.parseClock("8:5"))
        assertNull(RecordTimeRules.parseClock("08-30"))
    }

    @Test
    fun `past dates accept any valid minute while today and future are bounded`() {
        assertNull(RecordTimeRules.validate(today.minusDays(1), 23 * 60 + 59, today, 10 * 60))
        assertNull(RecordTimeRules.validate(today, 10 * 60, today, 10 * 60))
        assertEquals(RecordTimeRules.FUTURE_MESSAGE, RecordTimeRules.validate(today, 10 * 60 + 1, today, 10 * 60))
        assertEquals(RecordTimeRules.FUTURE_MESSAGE, RecordTimeRules.validate(today.plusDays(1), 0, today, 10 * 60))
        assertEquals(RecordTimeRules.FORMAT_MESSAGE, RecordTimeRules.validate(today, 24 * 60, today, 10 * 60))
    }

    @Test
    fun `local day and minute round trip through epoch millis`() {
        val day = LocalDate.of(2026, 12, 20)
        val millis = RecordTimeRules.millisAt(day, 7 * 60 + 5, zone)

        assertEquals(day, RecordTimeRules.dayOf(millis, zone))
        assertEquals(7 * 60 + 5, RecordTimeRules.minuteOfDay(millis, zone))
        assertEquals("07:05", RecordTimeRules.clockText(millis, zone))
        assertNull(RecordTimeRules.validate(day, "07:05", today, 0))
    }
}
