package com.joont.loseweight.domain.ai

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.MonthDay
import java.time.format.DateTimeFormatter
import java.util.Locale

object AiDraftDateRules {
    const val PAST_DAYS_ALLOWED = 2L

    private val fullDateFormats = listOf(
        DateTimeFormatter.ISO_LOCAL_DATE,
        DateTimeFormatter.ofPattern("yyyy/M/d"),
        DateTimeFormatter.ofPattern("yyyy-M-d"),
        DateTimeFormatter.ofPattern("yyyy.M.d"),
        DateTimeFormatter.ofPattern("yyyy年M月d日"),
    )
    private val monthDayFormats = listOf(
        DateTimeFormatter.ofPattern("M/d"),
        DateTimeFormatter.ofPattern("M-d"),
        DateTimeFormatter.ofPattern("M月d日"),
    )

    fun parse(value: String?, today: LocalDate): LocalDate? {
        val raw = value?.trim().orEmpty()
        if (raw.isBlank()) return today
        val parsed = when (raw.lowercase(Locale.ROOT).replace(" ", "")) {
            "today", "now", "今天", "今日", "当天" -> today
            "yesterday", "昨天", "昨日" -> today.minusDays(1)
            "daybeforeyesterday", "前天", "前日" -> today.minusDays(2)
            else -> parseFormattedDate(raw, today)
        }
        return parsed?.takeIf { isAllowed(it, today) }
    }

    fun allowedDates(today: LocalDate): List<LocalDate> =
        (0L..PAST_DAYS_ALLOWED).map { today.minusDays(it) }

    fun isAllowed(date: LocalDate, today: LocalDate): Boolean =
        !date.isBefore(today.minusDays(PAST_DAYS_ALLOWED)) && !date.isAfter(today)

    fun label(date: LocalDate, today: LocalDate): String = when (date) {
        today -> "今天"
        today.minusDays(1) -> "昨天"
        today.minusDays(2) -> "前天"
        else -> "${date.monthValue}月${date.dayOfMonth}日"
    }

    private fun parseFormattedDate(raw: String, today: LocalDate): LocalDate? {
        fullDateFormats.forEach { formatter ->
            runCatching { LocalDate.parse(raw, formatter) }.getOrNull()?.let { return it }
        }
        if ('T' in raw) {
            runCatching { LocalDateTime.parse(raw, DateTimeFormatter.ISO_LOCAL_DATE_TIME).toLocalDate() }
                .getOrNull()
                ?.let { return it }
        }
        monthDayFormats.forEach { formatter ->
            val monthDay = runCatching { MonthDay.parse(raw, formatter) }.getOrNull() ?: return@forEach
            val thisYear = runCatching { monthDay.atYear(today.year) }.getOrNull()
            val candidate = if (thisYear != null && !thisYear.isAfter(today)) {
                thisYear
            } else {
                runCatching { monthDay.atYear(today.year - 1) }.getOrNull()
            }
            if (candidate != null) return candidate
        }
        return null
    }
}
