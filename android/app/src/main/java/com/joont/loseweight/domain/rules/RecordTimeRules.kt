package com.joont.loseweight.domain.rules

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

/** 记录发生时间的统一规则：只支持本地日期 + 当天分钟，禁止未来时间。 */
object RecordTimeRules {
    const val FORMAT_MESSAGE = "时间请按 24 小时制填写，例如 08:30。"
    const val FUTURE_MESSAGE = "不能记录未来的时间。"

    fun parseClock(text: String): Int? {
        val parts = text.trim().replace('：', ':').split(':')
        if (parts.size != 2) return null
        val hour = parts[0].toIntOrNull() ?: return null
        val minute = parts[1].toIntOrNull() ?: return null
        if (parts[0].length !in 1..2 || parts[1].length != 2 || hour !in 0..23 || minute !in 0..59) {
            return null
        }
        return hour * 60 + minute
    }

    fun formatClock(minuteOfDay: Int): String {
        val safe = minuteOfDay.coerceIn(0, 23 * 60 + 59)
        return String.format(Locale.ROOT, "%02d:%02d", safe / 60, safe % 60)
    }

    fun millisAt(day: LocalDate, minuteOfDay: Int, zone: ZoneId = ZoneId.systemDefault()): Long =
        day.atStartOfDay(zone).plusMinutes(minuteOfDay.toLong()).toInstant().toEpochMilli()

    fun dayOf(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()

    fun minuteOfDay(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Int {
        val time = Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalTime()
        return time.hour * 60 + time.minute
    }

    fun clockText(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        formatClock(minuteOfDay(epochMillis, zone))

    fun validate(
        day: LocalDate,
        minuteOfDay: Int,
        today: LocalDate,
        nowMinuteOfDay: Int,
    ): String? {
        if (minuteOfDay !in 0..(23 * 60 + 59)) return FORMAT_MESSAGE
        if (day.isAfter(today)) return FUTURE_MESSAGE
        if (day == today && minuteOfDay > nowMinuteOfDay) return FUTURE_MESSAGE
        return null
    }

    fun validate(day: LocalDate, clock: String, today: LocalDate, nowMinuteOfDay: Int): String? {
        val minute = parseClock(clock) ?: return FORMAT_MESSAGE
        return validate(day, minute, today, nowMinuteOfDay)
    }
}
