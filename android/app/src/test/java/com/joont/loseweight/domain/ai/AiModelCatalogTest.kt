package com.joont.loseweight.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiModelCatalogTest {
    @Test
    fun `刷新模型保留名称与隐藏状态并添加新模型`() {
        val current = AiModelCatalog(
            listOf(
                AiModelOption("model-a", "日常对话"),
                AiModelOption("model-b", "不常用", hidden = true),
            ),
        )
        val merged = AiModelCatalogRules.merge(listOf("model-b", "model-a", "model-c"), current)
        assertEquals(listOf("model-b", "model-a", "model-c"), merged.options.map { it.id })
        assertEquals("日常对话", merged.options.first { it.id == "model-a" }.displayName)
        assertTrue(merged.options.first { it.id == "model-b" }.hidden)
        assertEquals("model-c", merged.options.first { it.id == "model-c" }.displayName)
    }

    @Test
    fun `模型可改名隐藏并恢复显示`() {
        val initial = AiModelCatalog(listOf(AiModelOption("model-a"), AiModelOption("model-b")))
        val renamed = AiModelCatalogRules.rename(initial, "model-a", "快速模型")
        assertEquals("快速模型", renamed.visible.first().label)

        val hidden = AiModelCatalogRules.hide(renamed, "model-b")
        assertEquals(listOf("model-a"), hidden.visible.map { it.id })
        assertEquals(1, hidden.hiddenCount)

        val restored = AiModelCatalogRules.restoreHidden(hidden)
        assertEquals(listOf("model-a", "model-b"), restored.visible.map { it.id })
        assertFalse(restored.options.any { it.hidden })
    }
}
