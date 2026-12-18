package com.joont.loseweight.domain.reminder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class ReminderScheduleTest {
    private val zone = ZoneId.of("Asia/Shanghai")

    private fun at(hour: Int, minute: Int, day: Int = 18): Long = ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, zone).toInstant().toEpochMilli()

    @Test fun allowedWindowIsEightToBeforeTwentyTwo() {
        assertFalse(ReminderSchedule.isAllowed(7 * 60 + 59))
        assertTrue(ReminderSchedule.isAllowed(8 * 60))
        assertTrue(ReminderSchedule.isAllowed(21 * 60 + 59))
        assertFalse(ReminderSchedule.isAllowed(22 * 60))
        assertFalse(ReminderSchedule.isAllowed(-1))
        assertFalse(ReminderSchedule.isAllowed(24 * 60))
    }

    @Test fun delayToLaterTodayAndAcrossMidnight() {
        assertEquals(60 * 60 * 1000L, ReminderSchedule.delayMillisUntilNext(at(7, 0), zone, 8 * 60))
        assertEquals(24 * 60 * 60 * 1000L, ReminderSchedule.delayMillisUntilNext(at(8, 0), zone, 8 * 60))
        assertEquals(60 * 1000L, ReminderSchedule.delayMillisUntilNext(at(8, 0), zone, 8 * 60 + 1))
        assertEquals(14 * 60 * 60 * 1000L, ReminderSchedule.delayMillisUntilNext(at(7, 59), zone, 21 * 60 + 59))
    }

    @Test fun weeklyReviewCrossesDaylightSavingGapByLocalClock() {
        val newYork = ZoneId.of("America/New_York")
        val beforeGap = ZonedDateTime.of(2026, 3, 7, 11, 0, 0, 0, newYork).toInstant().toEpochMilli()
        val delay = ReminderSchedule.delayMillisUntilNext(beforeGap, newYork, 10 * 60)
        assertEquals(22 * 60 * 60 * 1000L, delay)
        val scheduledLocal = java.time.Instant.ofEpochMilli(beforeGap + delay).atZone(newYork)
        assertEquals(10, scheduledLocal.hour)
        assertEquals(8, scheduledLocal.dayOfMonth)
    }

    @Test fun invalidTimeCannotBeScheduled() {
        assertThrows(IllegalArgumentException::class.java) { ReminderSchedule.delayMillisUntilNext(at(8, 0), zone, 22 * 60) }
        assertThrows(IllegalArgumentException::class.java) { ReminderSchedule.delayMillisUntilNext(at(8, 0), zone, 7 * 60 + 59) }
    }

    @Test fun waistReminderWaitsForSundayAndSkipsToNextWeekAtTheSameMoment() {
        // 2026-12-18 是周五，09:00 提醒在两天后的周日。
        assertEquals(47 * 60 * 60 * 1000L, ReminderSchedule.delayMillisUntilNextWeekly(at(10, 0, 18), zone, 9 * 60))
        // 正好在周日设置时刻触发过，则下一次是七天后，而不是当天重复。
        assertEquals(7 * 24 * 60 * 60 * 1000L, ReminderSchedule.delayMillisUntilNextWeekly(at(9, 0, 20), zone, 9 * 60))
        assertFalse(ReminderSchedule.isAllowed(22 * 60))
        assertThrows(IllegalArgumentException::class.java) { ReminderSchedule.delayMillisUntilNextWeekly(at(10, 0), zone, 22 * 60) }
    }
}
