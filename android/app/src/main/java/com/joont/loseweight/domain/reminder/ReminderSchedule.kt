package com.joont.loseweight.domain.reminder

import java.time.Duration
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/** 本地提醒时间规则：22:00–08:00 不安排提醒；不承诺精确到分钟。 */
object ReminderSchedule {
    const val EARLIEST_MINUTE = 8 * 60
    const val LATEST_MINUTE_EXCLUSIVE = 22 * 60

    fun isAllowed(minuteOfDay: Int): Boolean = minuteOfDay in EARLIEST_MINUTE until LATEST_MINUTE_EXCLUSIVE

    /** 返回从 nowMillis 到下一个设定本地时间的毫秒数；正好在设定时刻则取次日。 */
    fun delayMillisUntilNext(nowMillis: Long, zone: ZoneId, minuteOfDay: Int): Long {
        require(isAllowed(minuteOfDay)) { "reminder time is outside allowed window" }
        val now = ZonedDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), zone)
        var next = now.toLocalDate().atStartOfDay(zone).plusMinutes(minuteOfDay.toLong())
        if (!next.isAfter(now)) next = next.plusDays(1)
        return Duration.between(now, next).toMillis().coerceAtLeast(0L)
    }

    /** 腰围提醒固定在每周日，仅在 08:00–22:00 内安排；到点或已过当周时刻则顺延七天。 */
    fun delayMillisUntilNextWeekly(nowMillis: Long, zone: ZoneId, minuteOfDay: Int, weekday: DayOfWeek = DayOfWeek.SUNDAY): Long {
        require(isAllowed(minuteOfDay)) { "reminder time is outside allowed window" }
        val now = ZonedDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), zone)
        var days = (weekday.value - now.dayOfWeek.value + 7) % 7
        var next = now.toLocalDate().plusDays(days.toLong()).atStartOfDay(zone).plusMinutes(minuteOfDay.toLong())
        if (!next.isAfter(now)) next = next.plusDays(7)
        return Duration.between(now, next).toMillis().coerceAtLeast(0L)
    }
}
