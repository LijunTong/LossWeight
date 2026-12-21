package com.joont.loseweight.domain.ai

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.MonthDay
import java.time.format.DateTimeFormatter
import java.util.Locale

object AiDraftDateRules {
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
        return when (raw.lowercase(Locale.ROOT).replace(" ", "")) {
            "today", "now", "今天", "今日", "当天" -> today
            "yesterday", "昨天", "昨日" -> today.minusDays(1)
            "daybeforeyesterday", "前天", "前日" -> today.minusDays(2)
            else -> parseFormattedDate(raw, today)
        }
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
            runCatching { MonthDay.parse(raw, formatter).atYear(today.year) }.getOrNull()?.let { return it }
        }
        return null
    }
}
