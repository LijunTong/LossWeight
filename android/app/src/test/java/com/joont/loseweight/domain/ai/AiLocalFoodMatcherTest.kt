package com.joont.loseweight.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AiLocalFoodMatcherTest {
    private val instantNoodles = LocalFoodSnapshot(
        id = "ai_cn_093",
        name = "泡面（方便面）",
        kcalPer100g = 120.0,
        proteinPer100g = 5.0,
        fatPer100g = 5.0,
        carbsPer100g = 15.0,
        aliases = listOf("泡面", "方便面", "即食面"),
        defaultPortionLabel = "1桶",
        defaultPortionGrams = 450.0,
    )

    @Test
    fun `AI 的食物描述和口语名称可以匹配本地别名`() {
        assertEquals("ai_cn_093", AiLocalFoodMatcher.match("泡面(含少量汤)", listOf(instantNoodles))?.id)
        assertEquals("ai_cn_093", AiLocalFoodMatcher.match("一桶方便面", listOf(instantNoodles))?.id)
    }

    @Test
    fun `没有足够匹配时返回空而不是猜测`() {
        assertNull(AiLocalFoodMatcher.match("自制神秘酱", listOf(instantNoodles)))
        assertNull(AiLocalFoodMatcher.match("面", listOf(instantNoodles)))
    }

    @Test
    fun `预构建索引重复匹配结果与直接匹配一致`() {
        val index = AiLocalFoodIndex(listOf(instantNoodles))
        assertEquals("ai_cn_093", index.match("泡面(含少量汤)")?.id)
        assertNull(index.match("自制神秘酱"))
    }
}
