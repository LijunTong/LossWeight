package com.joont.loseweight.ui

import com.joont.loseweight.domain.rules.DailyAverageSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class TrendAverageTextTest {
    @Test
    fun singleRecordedIntakeDayShowsTrueAverageAndRecordedDays() {
        val text = trendIntakeAverageText(DailyAverageSummary(345.0, 1), 1310)

        assertEquals("已记录日均 345 / 预算 1,310 kcal", text)
        assertFalse(text.contains("49"))
    }

    @Test
    fun averagingTwoRecordedDaysRoundsHalfUpForDisplay() {
        val text = trendIntakeAverageText(DailyAverageSummary(372.5, 2), 1310)

        assertEquals("已记录日均 373 / 预算 1,310 kcal", text)
    }

    @Test
    fun noIntakeRecordSaysNoneInsteadOfZeroAverage() {
        val text = trendIntakeAverageText(DailyAverageSummary(null, 0), 1310)

        assertEquals("暂无记录 / 预算 1,310 kcal", text)
    }

    @Test
    fun waterUsesTheSameRecordedDayRule() {
        val recorded = trendWaterAverageText(DailyAverageSummary(250.0, 1), 1500)
        assertEquals("已记录日均 250 / 目标 1,500 ml", recorded)
        assertFalse(recorded.contains("35"))

        val none = trendWaterAverageText(DailyAverageSummary(null, 0), 1500)
        assertEquals("暂无记录 / 目标 1,500 ml", none)
        assertFalse(none.contains("35"))
    }
}
