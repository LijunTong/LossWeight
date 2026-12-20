package com.joont.loseweight.domain.ai

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiContextBuilderTest {
    private val input = AiHealthContextInput(
        targetKcal = 1540,
        proteinG = 83,
        fatG = 43,
        carbsG = 205,
        currentWeightKg = 62.0,
        goalWeightKg = 59.0,
        sevenDayChangeKg = -0.2,
        todayConsumedKcal = 520,
        todayProteinG = 24.0,
        effectiveDietDays14 = 8,
        averageIntake14 = 1480,
        averageProtein14 = 76.0,
        exerciseMinutes14 = 145,
        screeningReasons = listOf("PREGNANCY"),
        privateNotes = listOf("今天心情不好"),
    )

    @Test
    fun `默认只发送计划今日和体重摘要且排除筛查与备注`() {
        val snapshot = AiContextBuilder.build(input, AiContextScope.STANDARD)
        assertTrue(snapshot.text.contains("1540"))
        assertTrue(snapshot.text.contains("62.0"))
        assertTrue(snapshot.text.contains("520"))
        assertFalse(snapshot.text.contains("PREGNANCY"))
        assertFalse(snapshot.text.contains("心情"))
        assertFalse(snapshot.text.contains("有效饮食日"))
    }

    @Test
    fun `详细范围增加十四天摘要但永远不发送筛查与自由备注`() {
        val snapshot = AiContextBuilder.build(input, AiContextScope.DETAILED)
        assertTrue(snapshot.text.contains("有效饮食日 8"))
        assertTrue(snapshot.text.contains("运动 145 分钟"))
        assertFalse(snapshot.text.contains("PREGNANCY"))
        assertFalse(snapshot.text.contains("心情"))
    }
}
