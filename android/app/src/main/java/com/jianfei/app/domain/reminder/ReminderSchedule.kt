package com.jianfei.app.domain.reminder

import java.time.Duration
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
}
