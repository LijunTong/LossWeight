package com.joont.loseweight.domain.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DailyAverageCalculatorTest {
    @Test
    fun singleRecordedDayIsNotDilutedByUnrecordedDays() {
        val summary = DailyAverageCalculator.forRange(mapOf(7L to 345.0), 1L..7L)

        assertEquals(345.0, summary.average!!, 0.0001)
        assertEquals(1, summary.recordedDays)
    }

    @Test
    fun averageUsesOnlyRecordedDaysInsideRange() {
        val summary = DailyAverageCalculator.forRange(
            mapOf(1L to 345.0, 4L to 400.0, 8L to 9999.0),
            1L..7L,
        )

        assertEquals(372.5, summary.average!!, 0.0001)
        assertEquals(2, summary.recordedDays)
    }

    @Test
    fun noRecordedDaysHasNoAverage() {
        val summary = DailyAverageCalculator.forRange(emptyMap(), 1L..7L)

        assertNull(summary.average)
        assertEquals(0, summary.recordedDays)
    }

    @Test
    fun recordedZeroStillCountsAsRecordedDay() {
        val summary = DailyAverageCalculator.forRange(mapOf(2L to 0.0, 3L to 100.0), 1L..7L)

        assertEquals(50.0, summary.average!!, 0.0001)
        assertEquals(2, summary.recordedDays)
    }

    @Test
    fun invalidOrNegativeTotalsDoNotBecomeAverages() {
        val summary = DailyAverageCalculator.forRange(mapOf(1L to Double.NaN, 2L to -1.0), 1L..7L)

        assertNull(summary.average)
        assertEquals(0, summary.recordedDays)
    }
}
