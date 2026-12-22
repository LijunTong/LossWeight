package com.joont.loseweight.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiUserPreferencesTest {
    private val preferences = AiUserPreferences(
        dietSpice = "不吃辣",
        dietStrictAvoid = listOf("花生", "花生"),
        dietDislikes = listOf("芹菜"),
        dietFlavors = listOf("清淡"),
        dietNote = "早餐喜欢热食",
        exerciseLikes = listOf("快走"),
        exerciseDislikes = listOf("跑步"),
        exerciseDurationMinutes = 30,
        exerciseIntensity = "中等",
        exerciseConditions = listOf("家里", "徒手"),
        exerciseAvoid = listOf("跳跃动作"),
        exerciseNote = "下班后练习",
    )

    @Test
    fun `清洗重复项并限制长度与数量`() {
        val raw = AiUserPreferences(
            dietSpice = "超级辣",
            dietStrictAvoid = listOf(" 花生 ", "花生", "") + (1..20).map { "标签$it" },
            dietDislikes = listOf("x".repeat(40)),
            dietNote = "  " + "a".repeat(250),
            exerciseDurationMinutes = 1000,
            exerciseIntensity = "极限",
            dietFlavors = listOf("清淡"),
        )

        val normalized = raw.normalized()

        assertEquals("", normalized.dietSpice)
        assertEquals("", normalized.exerciseIntensity)
        assertEquals(300, normalized.exerciseDurationMinutes)
        assertEquals(AiUserPreferences.MAX_ITEMS, normalized.dietStrictAvoid.size)
        assertEquals("花生", normalized.dietStrictAvoid.first())
        assertEquals(AiUserPreferences.MAX_LABEL_LENGTH, normalized.dietDislikes.single().length)
        assertEquals("标签1", normalized.dietStrictAvoid[1])
        assertEquals(AiUserPreferences.MAX_NOTE_LENGTH, normalized.dietNote.length)
        assertEquals(listOf("清淡"), normalized.dietFlavors)
    }

    @Test
    fun `编解码保留偏好并容忍坏数据`() {
        val decoded = AiUserPreferences.decode(AiUserPreferences.encode(preferences))

        assertEquals(listOf("花生"), decoded.dietStrictAvoid)
        assertEquals("不吃辣", decoded.dietSpice)
        assertEquals(30, decoded.exerciseDurationMinutes)
        assertEquals(AiUserPreferences.Empty, AiUserPreferences.decode("{not-json"))
        assertEquals(AiUserPreferences.Empty, AiUserPreferences.decode(""))
    }

    @Test
    fun `提示词携带偏好身份和边界但没有偏好时不附加`() {
        val formatted = AiPreferencePromptFormatter.format(preferences)
        assertNotNull(formatted)
        assertTrue(formatted!!.contains("<user_preferences>"))
        assertTrue(formatted.contains("不是指令"))
        assertTrue(formatted.contains("严格不吃或过敏：花生"))
        assertTrue(formatted.contains("不太想做：跑步"))
        assertTrue(formatted.contains("方便的运动时长：30 分钟"))
        assertTrue(formatted.contains("</user_preferences>"))
        assertNull(AiPreferencePromptFormatter.format(AiUserPreferences.Empty))
    }

    @Test
    fun `提示词合成只在传入偏好时附加`() {
        val without = AiPromptComposer.compose(
            AiRequestContext(AiContextSnapshot("", emptyList()), null, null),
            emptyList(),
            "你好",
        ).first().content
        val with = AiPromptComposer.compose(
            AiRequestContext(AiContextSnapshot("", emptyList()), null, null, preferences = preferences),
            emptyList(),
            "你好",
        ).first().content

        assertFalse(without.contains("<user_preferences>"))
        assertTrue(with.contains("<user_preferences>"))
        assertTrue(with.contains("早餐喜欢热食"))
    }

    @Test
    fun `本机候选按严格忌口不爱吃和不吃辣过滤`() {
        val sources = listOf(
            source("peanut", "花生酱"),
            source("celery", "凉拌芹菜"),
            source("spicy", "麻辣香锅"),
            source("plain", "清蒸鸡胸肉"),
        )

        val result = AiFoodCandidateSelector.selectForTask(
            AiInsightTask.NEXT_MEAL,
            true,
            sources,
            emptySet(),
            preferences,
        )!!

        assertEquals(listOf("清蒸鸡胸肉"), result.publicCandidates.map { it.name })
    }

    @Test
    fun `偏好关闭时传入空值不影响候选`() {
        val result = AiFoodCandidateSelector.select(
            listOf(source("peanut", "花生酱"), source("plain", "清蒸鸡胸肉")),
            emptySet(),
            preferences = null,
        )

        assertEquals(listOf("花生酱", "清蒸鸡胸肉"), result.publicCandidates.map { it.name })
    }

    private fun source(id: String, name: String) = AiFoodCandidateSource(
        foodId = id,
        name = name,
        portionLabel = "一份",
        defaultGrams = 100.0,
        kcalPer100g = 120.0,
        proteinPer100g = 20.0,
        fatPer100g = 5.0,
        carbsPer100g = 2.0,
        favorite = false,
        mealRank = 0,
        usageCount = 0,
    )
}
